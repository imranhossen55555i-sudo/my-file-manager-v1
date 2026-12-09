import { Router } from 'express';
import { query } from '../db.js';
import { requireAuth } from '../middleware/auth.js';

const router = Router();
router.use(requireAuth);

router.post('/files/metadata/sync', async (req, res) => {
  try {
    const deviceId = String(req.body.device_id || 'default').slice(0, 120);
    const files = Array.isArray(req.body.files) ? req.body.files : [];

    for (const item of files) {
      await query(
        `INSERT INTO file_metadata (
          user_id, device_id, file_path, file_name, parent_path,
          mime_type, size_bytes, is_directory, checksum_sha256, modified_at, synced_at
        ) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, NOW())
        ON CONFLICT (user_id, file_path)
        DO UPDATE SET
          device_id = EXCLUDED.device_id,
          file_name = EXCLUDED.file_name,
          parent_path = EXCLUDED.parent_path,
          mime_type = EXCLUDED.mime_type,
          size_bytes = EXCLUDED.size_bytes,
          is_directory = EXCLUDED.is_directory,
          checksum_sha256 = EXCLUDED.checksum_sha256,
          modified_at = EXCLUDED.modified_at,
          synced_at = NOW()`,
        [
          req.user.id,
          deviceId,
          String(item.file_path || ''),
          String(item.file_name || ''),
          String(item.parent_path || ''),
          String(item.mime_type || 'application/octet-stream'),
          Number(item.size_bytes || 0),
          Boolean(item.is_directory),
          item.checksum_sha256 ? String(item.checksum_sha256) : null,
          Number(item.modified_at || Date.now())
        ]
      );
    }

    await query(
      'INSERT INTO sync_history (user_id, device_id, event_type, items_synced) VALUES ($1, $2, $3, $4)',
      [req.user.id, deviceId, 'METADATA_SYNC', files.length]
    );

    return res.json({ message: `Synced ${files.length} file metadata record(s).` });
  } catch (err) {
    console.error('Metadata sync error:', err);
    return res.status(500).json({ error: 'Metadata sync failed.' });
  }
});

router.get('/files/metadata', async (req, res) => {
  try {
    const result = await query(
      `SELECT id, file_path, file_name, parent_path, mime_type, size_bytes,
              is_directory, checksum_sha256, modified_at
       FROM file_metadata
       WHERE user_id = $1
       ORDER BY modified_at DESC
       LIMIT 500`,
      [req.user.id]
    );
    return res.json(result.rows);
  } catch {
    return res.status(500).json({ error: 'Unable to fetch file metadata.' });
  }
});

router.delete('/files/metadata', async (req, res) => {
  try {
    const filePath = String(req.query.file_path || '');
    await query('DELETE FROM file_metadata WHERE user_id = $1 AND file_path = $2', [req.user.id, filePath]);
    await query('INSERT INTO deleted_files (user_id, file_path) VALUES ($1, $2)', [req.user.id, filePath]);
    return res.json({ message: 'Metadata deleted.' });
  } catch {
    return res.status(500).json({ error: 'Delete failed.' });
  }
});

router.get('/favorites', async (req, res) => {
  try {
    const result = await query(
      'SELECT file_path, file_name, is_directory, size_bytes FROM favorites WHERE user_id = $1 ORDER BY added_at DESC',
      [req.user.id]
    );
    return res.json(result.rows);
  } catch {
    return res.status(500).json({ error: 'Failed to load favorites.' });
  }
});

router.post('/favorites', async (req, res) => {
  try {
    const filePath = String(req.body.file_path || '');
    const fileName = String(req.body.file_name || '');
    if (!filePath || !fileName) return res.status(400).json({ error: 'file_path and file_name required.' });

    await query(
      `INSERT INTO favorites (user_id, file_path, file_name, is_directory, size_bytes)
       VALUES ($1, $2, $3, $4, $5)
       ON CONFLICT (user_id, file_path) DO NOTHING`,
      [req.user.id, filePath, fileName, Boolean(req.body.is_directory), Number(req.body.size_bytes || 0)]
    );
    return res.json({ message: 'Added to favorites.' });
  } catch {
    return res.status(500).json({ error: 'Failed to save favorite.' });
  }
});

router.delete('/favorites', async (req, res) => {
  try {
    const filePath = String(req.query.file_path || '');
    await query('DELETE FROM favorites WHERE user_id = $1 AND file_path = $2', [req.user.id, filePath]);
    return res.json({ message: 'Removed from favorites.' });
  } catch {
    return res.status(500).json({ error: 'Failed to remove favorite.' });
  }
});

export default router;
