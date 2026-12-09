import pg from 'pg';
import { env } from './config/env.js';

const { Pool } = pg;

export const pool = new Pool({
  connectionString: env.databaseUrl,
  ssl: env.nodeEnv === 'production' && env.databaseSsl
    ? { rejectUnauthorized: false }
    : false,
  max: 15,
  idleTimeoutMillis: 30000
});

export async function query(text, params = []) {
  return pool.query(text, params);
}
