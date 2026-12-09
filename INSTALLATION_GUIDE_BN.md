# My File Manager – সম্পূর্ণ বাংলা Installation & Deployment Guide

## ১. প্রজেক্টের কাঠামো (Project Structure)
এই প্রজেক্টে দুটি অংশ রয়েছে:
1. **Android App (`/app`)**: Kotlin + Jetpack Compose + Material 3 (Matrix Hacker Theme), Room Offline Database, WorkManager Auto-Backup, Multi-format Archive Engine (ZIP, RAR, 7Z, TAR, GZIP, BZIP2, XZ, ISO), এবং Built-in Image/Text/Audio/Video/APK Viewer।
2. **Backend & Database (`/backend`)**: Node.js (Express) REST API + Railway PostgreSQL (`backend/sql/schema.sql`) + S3-Compatible Encrypted Object Storage + Nodemailer Password Reset।

---

## ২. Railway PostgreSQL এবং Backend Setup (ধাপসমূহ)
1. **Railway Account তৈরি করুন**: [railway.app](https://railway.app)-এ লগইন করে **New Project -> Provision PostgreSQL** সিলেক্ট করুন।
2. **Database Schema চালানো**: Railway-র Backend সার্ভিসটি `backend/railway.json` অনুযায়ী ডিপ্লয় হওয়ার সময় স্বয়ংক্রিয়ভাবে `npm run migrate` চালিয়ে `backend/sql/schema.sql` থেকে নিচের ১০টি টেবিল তৈরি করে নেবে:
   - `users`, `user_sessions`, `password_reset_tokens`, `devices`, `file_metadata`, `favorites`, `app_settings`, `backup_history`, `sync_history`, `deleted_files`
3. **S3 Storage Setup**: Cloudflare R2 / AWS S3 / Backblaze B2-তে একটি প্রাইভেট Bucket তৈরি করুন এবং Access Key ও Secret Key সংগ্রহ করুন।
4. **Environment Variables সেট করা**: Railway Backend সার্ভিসের **Variables** ট্যাবে নিচের ভেরিয়েবলগুলো যোগ করুন (`backend/.env.example` দেখুন):
   - `DATABASE_URL` (`${{Postgres.DATABASE_URL}}`)
   - `JWT_SECRET` (কমপক্ষে ৬৪ অক্ষরের র‍্যান্ডম কী)
   - `S3_ENDPOINT`, `S3_REGION`, `S3_BUCKET`, `S3_ACCESS_KEY_ID`, `S3_SECRET_ACCESS_KEY`
   - `SMTP_HOST`, `SMTP_PORT`, `SMTP_USER`, `SMTP_PASS`, `SMTP_FROM`
5. **Health Check যাচাই**: ডিপ্লয় হওয়ার পর ব্রাউজারে `https://your-app.up.railway.app/health` ওপেন করে দেখুন `"database":"connected"` আসছে কি না।

---

## ৩. Android Studio-তে রান ও APK তৈরি করা
1. সম্পূর্ণ প্রজেক্ট ফোল্ডারটি **Android Studio**-তে Open করুন।
2. Gradle Sync সম্পন্ন হলে:
   - সরাসরি ডিভাইস বা এমুলেটরে চালাতে **Run (▶)** বাটনে ক্লিক করুন।
   - **Installable APK** তৈরি করতে মেনু থেকে **Build -> Build Bundle(s) / APK(s) -> Build APK(s)** সিলেক্ট করুন অথবা টার্মিনালে চালান:
     ```bash
     ./gradlew assembleDebug
     ```
     APK পাওয়া যাবে: `app/build/outputs/apk/debug/app-debug.apk`
3. Release APK/AAB বানাতে:
   ```bash
   ./gradlew assembleRelease
   ```

---

## ৪. অ্যাপ ব্যবহারের নিয়ম
1. **Server Config**: প্রথমবার অ্যাপ চালু করে Login স্ক্রিনের **Server Config** বাটনে ট্যাপ করে আপনার Railway Backend HTTPS URL (অথবা লোকাল এমুলেটরে `http://10.0.2.2:3000/`) দিয়ে **Save & Test** চাপুন।
2. **Registration ও Login**: **Create New Account** দিয়ে Username, Email ও Password রেজিস্টার করুন। সফল হলে **ACCOUNT CREATED SUCCESSFULLY** দেখাবে এবং Login স্ক্রিনে ফিরিয়ে নেবে।
3. **File Manager ও SD Card**: Home Dashboard থেকে **Mount** বাটনে ট্যাপ করে ডিভাইসের Internal Folder বা SD Card সিলেক্ট করুন, অথবা **Import Media / Import Files** দিয়ে ফাইল ইমপোর্ট করুন।
4. **Archive Manager**: ফাইল সিলেক্ট করে ZIP (AES-256 Password ও Split Archive সহ), 7Z, TAR, GZIP, BZIP2, XZ তৈরি করুন অথবা ZIP, RAR, 7Z, TAR, GZIP, BZIP2, XZ, ISO এক্সট্র্যাক্ট করুন।
5. **Cloud Backup & Offline Mode**: ইন্টারনেট না থাকলেও ফাইল ম্যানেজার ও রুম (Room) ক্যাশ কাজ করবে; ইন্টারনেট ফিরে এলে Pending Sync এবং Daily/Weekly Automatic Backup স্বয়ংক্রিয়ভাবে ক্লাউডে আপলোড হবে।
