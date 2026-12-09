import cors from 'cors';
import express from 'express';
import helmet from 'helmet';
import { env } from './config/env.js';
import { query } from './db.js';
import { globalLimiter } from './middleware/rateLimit.js';
import authRoutes from './routes/auth.js';
import backupRoutes from './routes/backup.js';
import filesRoutes from './routes/files.js';
import settingsRoutes from './routes/settings.js';

const app = express();

app.set('trust proxy', 1);
app.use(helmet());
app.use(cors({ origin: false })); // Native mobile REST API client; disallow arbitrary browser CORS
app.use(express.json({ limit: '5mb' }));
app.use(globalLimiter);

app.get('/health', async (_req, res) => {
  try {
    await query('SELECT 1');
    return res.json({
      status: 'ok',
      database: 'connected',
      timestamp: new Date().toISOString()
    });
  } catch {
    return res.status(503).json({
      status: 'degraded',
      database: 'disconnected',
      timestamp: new Date().toISOString()
    });
  }
});

app.use('/api/auth', authRoutes);
app.use('/api', filesRoutes);
app.use('/api/backup', backupRoutes);
app.use('/api', settingsRoutes);

app.use((_req, res) => {
  res.status(404).json({ error: 'Endpoint not found' });
});

app.listen(env.port, () => {
  console.log(`My File Manager Backend listening on port ${env.port}`);
});
