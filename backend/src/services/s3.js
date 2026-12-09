import {
  DeleteObjectCommand,
  GetObjectCommand,
  PutObjectCommand,
  S3Client
} from '@aws-sdk/client-s3';
import { env } from '../config/env.js';

function createS3Client() {
  if (!env.s3.bucket || !env.s3.accessKeyId || !env.s3.secretAccessKey) {
    return null;
  }
  return new S3Client({
    region: env.s3.region,
    endpoint: env.s3.endpoint || undefined,
    forcePathStyle: Boolean(env.s3.endpoint),
    credentials: {
      accessKeyId: env.s3.accessKeyId,
      secretAccessKey: env.s3.secretAccessKey
    }
  });
}

const s3Client = createS3Client();

export function isS3Configured() {
  return Boolean(s3Client && env.s3.bucket);
}

export async function uploadEncryptedBackupObject(objectKey, buffer, contentType = 'application/zip') {
  if (!s3Client) {
    throw new Error('S3 Object Storage is not configured on the server.');
  }
  const cmd = new PutObjectCommand({
    Bucket: env.s3.bucket,
    Key: objectKey,
    Body: buffer,
    ContentType: contentType,
    ServerSideEncryption: 'AES256'
  });
  await s3Client.send(cmd);
}

export async function getBackupObjectStream(objectKey) {
  if (!s3Client) {
    throw new Error('S3 Object Storage is not configured on the server.');
  }
  const cmd = new GetObjectCommand({
    Bucket: env.s3.bucket,
    Key: objectKey
  });
  const response = await s3Client.send(cmd);
  return response.Body;
}

export async function deleteBackupObject(objectKey) {
  if (!s3Client) return;
  const cmd = new DeleteObjectCommand({
    Bucket: env.s3.bucket,
    Key: objectKey
  });
  await s3Client.send(cmd);
}
