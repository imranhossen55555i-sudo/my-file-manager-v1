import crypto from 'node:crypto';
import { Router } from 'express';
import multer from 'multer';
import { query } from '../db.js';
import { requireAuth } from '../middleware/auth.js';
import {
  deleteBackupObject,
  getBackupObjectStream,
  isS3Configured,
  uploadEncryptedBackupObject
} from '../services/s3.js';

const router = Router();
router.use(requireAuth);

const upload = multer({
  storage: multer.memoryStorage(),
  limits: { fileSize: 100 * 1024 * 1024 } // 100 MB per backup snapshot
});

router.post('/upload', upload.single('file'), async (req, res) => {
  try {
    if (!isS3Configured()) {
      return res.status(503).json({ error: 'S3 Object Storage credentials are not configured on server.' });
    }
    if (!req.file) {
      return res.status(400).json({ error: 'Backup archive file is required.' });
    }

    const backupId = crypto.randomUUID();
    const backupName = String(req.body.backup_name || 'vault_backup').slice(0, 200);
    const rawFormat = String(req.body.archive_format || 'zip').toLowerCase();
    const archiveFormat = ['zip', '7z', 'tar', 'tar.gz'].includes(rawFormat) ? rawFormat : 'zip';
    const fileCount = Math.max(1, Number(req.body.file_count || 1) || 1);
    const backupType = String(req.body.backup_type || 'MANUAL').slice(0, 24);
    const encrypted = String(req.body.encrypted || 'true') === 'true';

    // Strict per-user S3 key isolation
    const objectKey = `backups/${req.user.id}/${backupId}.${archiveFormat}`;
    await uploadEncryptedBackupObject(objectKey, req.file.buffer, req.file.mimetype || 'application/zip');

    const inserted = await query(
      `INSERT INTO backup_history (
        id, user_id, backup_name, archive_format, size_bytes, file_count,
        s3_object_key, status, backup_type, encrypted
      ) VALUES ($1, $2, $3, $4, $5, $6, $7, 'COMPLETED', $8, $9)
      RETURNING id, backup_name, archive_format, size_bytes, file_count, s3_object_key,
                status, backup_type, encrypted, created_at,
                (EXTRACT(EPOCH FROM created_at) * 1000)::BIGINT AS created_at_ms`,
      [
        backupId,
        req.user.id,
        backupName,
        archiveFormat,
        req.file.size,
        fileCount,
        objectKey,
        backupType,
        encrypted
      ]
    );

    await query(
      'INSERT INTO sync_history (user_id, event_type, items_synced) VALUES ($1, $2, $3)',
      [req.user.id, 'CLOUD_BACKUP', fileCount]
    );

    return res.status(201).json(inserted.rows[0]);
  } catch (err) {
    console.error('Backup upload error:', err);
    return res.status(500).json({ error: err.message || 'Cloud backup upload failed.' });
  }
});

router.get('/history', async (req, res) => {
  try {
    const result = await query(
      `SELECT id, backup_name, archive_format, size_bytes, file_count, s3_object_key,
              status, backup_type, encrypted, created_at,
              (EXTRACT(EPOCH FROM created_at) * 1000)::BIGINT AS created_at_ms
       FROM backup_history
       WHERE user_id = $1
       ORDER BY created_at DESC`,
      [req.user.id]
    );
    return res.json({ backups: result.rows });
  } catch {
    return res.status(500).json({ error: 'Unable to fetch backup history.' });
  }
});

router.get('/download/:backupId', async (req, res) => {
  try {
    if (!/^[0-9a-f-]{36}$/i.test(req.params.backupId)) {
      return res.status(400).json({ error: 'Invalid backup ID.' });
    }
    const found = await query(
      'SELECT id, backup_name, archive_format, s3_object_key FROM backup_history WHERE id = $1 AND user_id = $2 LIMIT 1',
      [req.params.backupId, req.user.id]
    );
    if (found.rows.length === 0) {
      return res.status(404).json({ error: 'Backup record not found.' });
    }
    const row = found.rows[0];
    const safeFilename = row.backup_name.replace(/[^a-zA-Z0-9._-]/g, '_');
    const bodyStream = await getBackupObjectStream(row.s3_object_key);
    res.setHeader('Content-Disposition', `attachment; filename="${safeFilename}.${row.archive_format}"`);
    res.setHeader('Content-Type', 'application/zip');
    bodyStream.pipe(res);
  } catch (err) {
    console.error('Backup download error:', err);
    return res.status(500).json({ error: 'Failed to stream backup archive from S3.' });
  }
});

router.delete('/:backupId', async (req, res) => {
  try {
    if (!/^[0-9a-f-]{36}$/i.test(req.params.backupId)) {
      return res.status(400).json({ error: 'Invalid backup ID.' });
    }
    const found = await query(
      'DELETE FROM backup_history WHERE id = $1 AND user_id = $2 RETURNING s3_object_key',
      [req.params.backupId, req.user.id]
    );
    if (found.rows.length === 0) {
      return res.status(404).json({ error: 'Backup not found.' });
    }
    await deleteBackupObject(found.rows[0].s3_object_key);
    return res.json({ message: 'Backup deleted from PostgreSQL and S3 storage.' });
  } catch (err) {
    console.error('Backup delete error:', err);
    return res.status(500).json({ error: 'Failed to delete backup.' });
  }
});

export default router;
