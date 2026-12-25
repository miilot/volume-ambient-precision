# Volume Ambient

แอปทดลองปรับระดับเสียงสื่อ Android ด้วย Kotlin และ Jetpack Compose

## ข้อจำกัดที่ควรรู้

- ปรับได้เฉพาะ `STREAM_MUSIC` ไม่สามารถควบคุมเสียงจากทุกแอปหรือทุก audio stream แยกกันได้
- ค่าจากไมโครโฟนเป็น dBFS โดยประมาณ ไม่ใช่ dBA ที่ผ่านการสอบเทียบ โหมด “จำกัดเสียง” เป็นเพียงการจำกัดระดับสตรีม ไม่ใช่การรับรองความปลอดภัยหรือมาตรฐาน WHO
- ไมโครโฟนอาจรับเสียงจากลำโพงของเครื่องเอง จึงอาจทำให้ค่าที่อ่านได้คลาดเคลื่อน
- เมื่อพบหูฟัง Bluetooth, USB หรือแบบมีสาย แอปจะหยุดปรับระดับเสียง
- ต้องเริ่มบริการจากหน้าจอแอปหลังอนุญาตไมโครโฟน และบน Android 13 ขึ้นไปต้องอนุญาตการแจ้งเตือนด้วย เพื่อให้แสดงสถานะ foreground notification ได้ชัดเจน

## Build

ต้องใช้ JDK 17 และ Android SDK Platform 35:

```bash
./gradlew assembleDebug
```

ไฟล์ APK อยู่ที่ `app/build/outputs/apk/debug/app-debug.apk` โดย workflow
`Build Volume Ambient APK` จะ build และแนบ APK เป็น artifact เมื่อ push เข้า `main`
หรือสั่งรันจาก GitHub Actions
