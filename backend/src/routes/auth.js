import crypto from 'node:crypto';
import bcrypt from 'bcryptjs';
import { Router } from 'express';
import jwt from 'jsonwebtoken';
import { env } from '../config/env.js';
import { query } from '../db.js';
import { requireAuth } from '../middleware/auth.js';
import { authLimiter } from '../middleware/rateLimit.js';
import { sendPasswordResetEmail } from '../services/mailer.js';

const router = Router();

function sha256(value) {
  return crypto.createHash('sha256').update(value).digest('hex');
}

function signAccessToken(user) {
  return jwt.sign(
    { sub: user.id, username: user.username, email: user.email },
    env.jwtSecret,
    { expiresIn: env.accessTokenTtlSec }
  );
}

router.post('/register', authLimiter, async (req, res) => {
  try {
    const username = String(req.body.username || '').trim();
    const email = String(req.body.email || '').trim().toLowerCase();
    const password = String(req.body.password || '');
    const confirmPassword = String(req.body.confirm_password || '');

    if (username.length < 3 || !/^[a-zA-Z0-9_.-]+$/.test(username)) {
      return res.status(400).json({ error: 'Username must be >= 3 characters (letters, numbers, _, ., -).' });
    }
    if (!email || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
      return res.status(400).json({ error: 'Valid email address is required.' });
    }
    if (password.length < 8) {
      return res.status(400).json({ error: 'Password must be at least 8 characters.' });
    }
    if (password !== confirmPassword) {
      return res.status(400).json({ error: 'Password and Confirm Password do not match.' });
    }

    const existing = await query(
      'SELECT id, username, email FROM users WHERE LOWER(username) = LOWER($1) OR LOWER(email) = LOWER($2) LIMIT 1',
      [username, email]
    );
    if (existing.rows.length > 0) {
      return res.status(409).json({ error: 'Username or Email Address is already registered.' });
    }

    const passwordHash = await bcrypt.hash(password, 12);
    const inserted = await query(
      `INSERT INTO users (username, email, password_hash)
       VALUES ($1, $2, $3)
       RETURNING id, username, email, email_verified, account_status, created_at`,
      [username, email, passwordHash]
    );
    const user = inserted.rows[0];
    await query('INSERT INTO app_settings (user_id) VALUES ($1) ON CONFLICT DO NOTHING', [user.id]);

    return res.status(201).json({
      message: 'ACCOUNT CREATED SUCCESSFULLY',
      user
    });
  } catch (err) {
    console.error('Register error:', err);
    return res.status(500).json({ error: 'Unable to create account.' });
  }
});

router.post('/login', authLimiter, async (req, res) => {
  try {
    const identifier = String(req.body.identifier || '').trim();
    const password = String(req.body.password || '');
    const deviceName = String(req.body.device_name || 'Android Device').slice(0, 120);
    const deviceId = String(req.body.device_id || 'default').slice(0, 120);

    if (!identifier || !password) {
      return res.status(400).json({ error: 'Username/Email and Password are required.' });
    }

    const found = await query(
      `SELECT id, username, email, password_hash, email_verified, account_status,
              failed_login_attempts, locked_until, created_at
       FROM users
       WHERE LOWER(username) = LOWER($1) OR LOWER(email) = LOWER($1)
       LIMIT 1`,
      [identifier]
    );

    if (found.rows.length === 0) {
      return res.status(401).json({ error: 'Invalid username/email or password.' });
    }

    const user = found.rows[0];
    if (user.account_status !== 'active') {
      return res.status(403).json({ error: 'Account is suspended or inactive.' });
    }
    if (user.locked_until && new Date(user.locked_until) > new Date()) {
      return res.status(429).json({ error: 'Account temporarily locked due to failed login attempts. Try again later.' });
    }

    const valid = await bcrypt.compare(password, user.password_hash);
    if (!valid) {
      const nextAttempts = user.failed_login_attempts + 1;
      const lockUntil = nextAttempts >= 5 ? new Date(Date.now() + 15 * 60 * 1000) : null;
      await query(
        'UPDATE users SET failed_login_attempts = $1, locked_until = $2, updated_at = NOW() WHERE id = $3',
        [nextAttempts, lockUntil, user.id]
      );
      return res.status(401).json({ error: 'Invalid username/email or password.' });
    }

    await query(
      'UPDATE users SET failed_login_attempts = 0, locked_until = NULL, updated_at = NOW() WHERE id = $1',
      [user.id]
    );

    const rawRefresh = crypto.randomBytes(48).toString('hex');
    const refreshHash = sha256(rawRefresh);
    const expiresAt = new Date(Date.now() + env.refreshTokenDays * 24 * 60 * 60 * 1000);

    await query(
      'INSERT INTO user_sessions (user_id, refresh_token_hash, device_name, expires_at) VALUES ($1, $2, $3, $4)',
      [user.id, refreshHash, deviceName, expiresAt]
    );

    await query(
      `INSERT INTO devices (user_id, device_id, device_name, last_seen_at)
       VALUES ($1, $2, $3, NOW())
       ON CONFLICT (user_id, device_id)
       DO UPDATE SET device_name = EXCLUDED.device_name, last_seen_at = NOW()`,
      [user.id, deviceId, deviceName]
    );

    const accessToken = signAccessToken(user);
    return res.json({
      message: 'Login successful',
      access_token: accessToken,
      refresh_token: rawRefresh,
      expires_in_seconds: env.accessTokenTtlSec,
      user: {
        id: user.id,
        username: user.username,
        email: user.email,
        email_verified: user.email_verified,
        account_status: user.account_status,
        created_at: user.created_at
      }
    });
  } catch (err) {
    console.error('Login error:', err);
    return res.status(500).json({ error: 'Authentication service error.' });
  }
});

router.post('/refresh', async (req, res) => {
  try {
    const rawRefresh = String(req.body.refresh_token || '').trim();
    if (!rawRefresh) {
      return res.status(400).json({ error: 'refresh_token is required.' });
    }
    const hash = sha256(rawRefresh);
    const sessionRes = await query(
      `SELECT s.id AS session_id, s.expires_at, u.id, u.username, u.email, u.account_status
       FROM user_sessions s
       JOIN users u ON u.id = s.user_id
       WHERE s.refresh_token_hash = $1 AND s.expires_at > NOW()
       LIMIT 1`,
      [hash]
    );
    if (sessionRes.rows.length === 0) {
      return res.status(401).json({ error: 'Refresh session expired or invalid.' });
    }

    const row = sessionRes.rows[0];
    if (row.account_status !== 'active') {
      return res.status(403).json({ error: 'Account inactive.' });
    }

    const nextRefresh = crypto.randomBytes(48).toString('hex');
    const nextHash = sha256(nextRefresh);
    const nextExpires = new Date(Date.now() + env.refreshTokenDays * 24 * 60 * 60 * 1000);

    await query(
      'UPDATE user_sessions SET refresh_token_hash = $1, expires_at = $2 WHERE id = $3',
      [nextHash, nextExpires, row.session_id]
    );

    const accessToken = signAccessToken(row);
    return res.json({
      access_token: accessToken,
      refresh_token: nextRefresh,
      expires_in_seconds: env.accessTokenTtlSec
    });
  } catch (err) {
    console.error('Refresh error:', err);
    return res.status(500).json({ error: 'Token refresh failed.' });
  }
});

router.post('/logout', async (req, res) => {
  try {
    const rawRefresh = String(req.body.refresh_token || '').trim();
    if (rawRefresh) {
      await query('DELETE FROM user_sessions WHERE refresh_token_hash = $1', [sha256(rawRefresh)]);
    }
    return res.json({ message: 'Logged out successfully.' });
  } catch {
    return res.json({ message: 'Logged out.' });
  }
});

router.post('/forgot-password', authLimiter, async (req, res) => {
  try {
    const email = String(req.body.email || '').trim().toLowerCase();
    if (!email) {
      return res.status(400).json({ error: 'Email address is required.' });
    }

    const found = await query('SELECT id, username, email FROM users WHERE LOWER(email) = LOWER($1) LIMIT 1', [email]);
    if (found.rows.length > 0) {
      const user = found.rows[0];
      const rawToken = crypto.randomBytes(24).toString('hex');
      const tokenHash = sha256(rawToken);
      const expiresAt = new Date(Date.now() + 15 * 60 * 1000);

      await query(
        'INSERT INTO password_reset_tokens (user_id, token_hash, expires_at) VALUES ($1, $2, $3)',
        [user.id, tokenHash, expiresAt]
      );

      await sendPasswordResetEmail(user.email, user.username, rawToken);
    }

    return res.json({
      message: 'If the email is registered, a password reset token has been sent (valid for 15 minutes).'
    });
  } catch (err) {
    console.error('Forgot password error:', err);
    return res.status(500).json({ error: err.message || 'Unable to process password reset request.' });
  }
});

router.post('/reset-password', authLimiter, async (req, res) => {
  try {
    const rawToken = String(req.body.token || '').trim();
    const newPassword = String(req.body.new_password || '');
    const confirmPassword = String(req.body.confirm_password || '');

    if (!rawToken || newPassword.length < 8 || newPassword !== confirmPassword) {
      return res.status(400).json({ error: 'Valid token and matching >= 8 char passwords are required.' });
    }

    const tokenHash = sha256(rawToken);
    const found = await query(
      `SELECT id, user_id
       FROM password_reset_tokens
       WHERE token_hash = $1 AND used_at IS NULL AND expires_at > NOW()
       LIMIT 1`,
      [tokenHash]
    );
    if (found.rows.length === 0) {
      return res.status(400).json({ error: 'Reset token is invalid, expired, or already used.' });
    }

    const row = found.rows[0];
    const nextHash = await bcrypt.hash(newPassword, 12);
    await query('UPDATE users SET password_hash = $1, failed_login_attempts = 0, locked_until = NULL, updated_at = NOW() WHERE id = $2', [nextHash, row.user_id]);
    await query('UPDATE password_reset_tokens SET used_at = NOW() WHERE id = $1', [row.id]);
    await query('DELETE FROM user_sessions WHERE user_id = $1', [row.user_id]);

    return res.json({ message: 'Password reset successful. Please login with your new password.' });
  } catch (err) {
    console.error('Reset password error:', err);
    return res.status(500).json({ error: 'Password reset failed.' });
  }
});

router.get('/profile', requireAuth, async (req, res) => {
  try {
    const found = await query(
      'SELECT id, username, email, email_verified, account_status, created_at FROM users WHERE id = $1 LIMIT 1',
      [req.user.id]
    );
    if (found.rows.length === 0) {
      return res.status(404).json({ error: 'User not found.' });
    }
    return res.json(found.rows[0]);
  } catch {
    return res.status(500).json({ error: 'Failed to load profile.' });
  }
});

router.post('/change-password', requireAuth, async (req, res) => {
  try {
    const currentPassword = String(req.body.current_password || '');
    const newPassword = String(req.body.new_password || '');
    if (newPassword.length < 8) {
      return res.status(400).json({ error: 'New password must be at least 8 characters.' });
    }
    const found = await query('SELECT password_hash FROM users WHERE id = $1 LIMIT 1', [req.user.id]);
    if (found.rows.length === 0) return res.status(404).json({ error: 'User not found.' });

    const valid = await bcrypt.compare(currentPassword, found.rows[0].password_hash);
    if (!valid) return res.status(401).json({ error: 'Current password is incorrect.' });

    const newHash = await bcrypt.hash(newPassword, 12);
    await query('UPDATE users SET password_hash = $1, updated_at = NOW() WHERE id = $2', [newHash, req.user.id]);
    return res.json({ message: 'Password changed successfully.' });
  } catch {
    return res.status(500).json({ error: 'Unable to update password.' });
  }
});

export default router;
