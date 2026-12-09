# Railway Deployment Guide – My File Manager Backend

## 1. Prerequisites
- A [Railway](https://railway.app/) account
- An S3-compatible bucket (Cloudflare R2, AWS S3, or Backblaze B2) for encrypted backup binary storage
- An SMTP account (e.g., Gmail App Password, Resend SMTP, or Brevo) for Forgot Password emails

## 2. Provision Railway PostgreSQL
1. Open Railway Dashboard -> **New Project** -> **Provision PostgreSQL**.
2. Open the PostgreSQL service -> **Variables** tab and copy `DATABASE_URL`.
3. Optionally test schema creation locally or let Railway run `npm run migrate` automatically on deploy (`railway.json` runs `npm run migrate && npm start`).

## 3. Deploy the Node.js Backend
1. Push the `/backend` folder to a GitHub repository (or deploy directly via Railway CLI: `railway up`).
2. Add a new service in the same Railway project pointing to the `/backend` root directory.
3. Configure the following Environment Variables in Railway -> **Variables**:
   - `NODE_ENV=production`
   - `DATABASE_URL=${{Postgres.DATABASE_URL}}`
   - `DATABASE_SSL=true`
   - `JWT_SECRET=<generate a random 64-char hex string>`
   - `S3_ENDPOINT=<your S3/R2 endpoint URL>`
   - `S3_REGION=auto`
   - `S3_BUCKET=<your bucket name>`
   - `S3_ACCESS_KEY_ID=<your key id>`
   - `S3_SECRET_ACCESS_KEY=<your secret key>`
   - `SMTP_HOST=<smtp host>`
   - `SMTP_PORT=587`
   - `SMTP_USER=<smtp username>`
   - `SMTP_PASS=<smtp password>`
   - `SMTP_FROM=no-reply@yourdomain.com`

## 4. Verify Health & Connect Android App
1. Once Railway generates your public domain (e.g., `https://my-file-manager-api.up.railway.app`), visit:
   `https://my-file-manager-api.up.railway.app/health`
   Expected JSON: `{"status":"ok","database":"connected","timestamp":"..."}`
2. Open **My File Manager** on Android -> tap **Server Config** on the Login screen (or in **Settings**) -> enter your Railway HTTPS URL -> tap **Save & Test**.
