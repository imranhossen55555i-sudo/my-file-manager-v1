import nodemailer from 'nodemailer';
import { env } from '../config/env.js';

export async function sendPasswordResetEmail(toEmail, username, rawToken) {
  if (!env.smtp.host || !env.smtp.user || !env.smtp.pass) {
    throw new Error('SMTP email delivery is not configured on the server.');
  }

  const transporter = nodemailer.createTransport({
    host: env.smtp.host,
    port: env.smtp.port,
    secure: env.smtp.port === 465,
    auth: {
      user: env.smtp.user,
      pass: env.smtp.pass
    }
  });

  await transporter.sendMail({
    from: env.smtp.from,
    to: toEmail,
    subject: 'My File Manager - Password Reset Token',
    text: [
      `Hello ${username},`,
      '',
      'You requested a password reset for your My File Manager vault account.',
      `Your one-time reset token (expires in 15 minutes):`,
      '',
      rawToken,
      '',
      'Enter this token inside the app Forgot Password screen to set a new password.',
      'If you did not request this, ignore this email.'
    ].join('\n')
  });
}
