import { Router } from 'express';
import { query } from '../db.js';
import { requireAuth } from '../middleware/auth.js';

const router = Router();
router.use(requireAuth);

router.get('/settings', async (req, res) => {
  try {
    const result = await query(
      `SELECT dark_theme, matrix_animation_enabled, animation_speed,
              animation_brightness, auto_backup_frequency, auto_sync_enabled
       FROM app_settings WHERE user_id = $1 LIMIT 1`,
      [req.user.id]
    );
    if (result.rows.length === 0) {
      return res.json({
        dark_theme: true,
        matrix_animation_enabled: true,
        animation_speed: 1.0,
        animation_brightness: 0.85,
        auto_backup_frequency: 'OFF',
        auto_sync_enabled: true
      });
    }
    return res.json(result.rows[0]);
  } catch {
    return res.status(500).json({ error: 'Unable to fetch settings.' });
  }
});

router.put('/settings', async (req, res) => {
  try {
    const darkTheme = Boolean(req.body.dark_theme ?? true);
    const matrixAnim = Boolean(req.body.matrix_animation_enabled ?? true);
    const speed = Number(req.body.animation_speed ?? 1.0);
    const brightness = Number(req.body.animation_brightness ?? 0.85);
    const freq = String(req.body.auto_backup_frequency || 'OFF').slice(0, 16);
    const autoSync = Boolean(req.body.auto_sync_enabled ?? true);

    const result = await query(
      `INSERT INTO app_settings (
        user_id, dark_theme, matrix_animation_enabled, animation_speed,
        animation_brightness, auto_backup_frequency, auto_sync_enabled, updated_at
      ) VALUES ($1, $2, $3, $4, $5, $6, $7, NOW())
      ON CONFLICT (user_id)
      DO UPDATE SET
        dark_theme = EXCLUDED.dark_theme,
        matrix_animation_enabled = EXCLUDED.matrix_animation_enabled,
        animation_speed = EXCLUDED.animation_speed,
        animation_brightness = EXCLUDED.animation_brightness,
        auto_backup_frequency = EXCLUDED.auto_backup_frequency,
        auto_sync_enabled = EXCLUDED.auto_sync_enabled,
        updated_at = NOW()
      RETURNING dark_theme, matrix_animation_enabled, animation_speed,
                animation_brightness, auto_backup_frequency, auto_sync_enabled`,
      [req.user.id, darkTheme, matrixAnim, speed, brightness, freq, autoSync]
    );
    return res.json(result.rows[0]);
  } catch {
    return res.status(500).json({ error: 'Unable to save settings.' });
  }
});

export default router;
