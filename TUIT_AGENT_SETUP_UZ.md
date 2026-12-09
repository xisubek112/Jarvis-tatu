# MARK LVIII + TUIT AI Agent — MVP integratsiya

## Nimalar tayyor
- FastAPI backend.
- Bearer token bilan himoyalangan API.
- Gemini server-side chat.
- Obsidian Markdown fayllarini yuklash endpointi.
- Yuklangan Markdown yozuvlaridan sodda kalit-so'z qidiruvi.
- LMS connector status endpointi (hozircha ulanmagan, faqat read-only reja).

## Render'ga joylash
1. Render Dashboard → New → Blueprint.
2. GitHub'dan `xisubek112/Jarvis-tatu` repository'sini tanlang.
3. Render `render.yaml` faylini topadi.
4. `GEMINI_API_KEY` qiymatini Render Environment'da kiriting.
5. Deploy tugagach, service URL'ni saqlang.

Render Free web service 15 daqiqa inbound traffic bo'lmasa uxlaydi va taxminan bir daqiqada uyg'onadi. Uning lokal fayl tizimi vaqtinchalik: SQLite ma'lumotlari restart/redeploy/sleep'da yo'qolishi mumkin. Hozirgi MVP uchun Obsidian vault'dan qayta sinxronlash mumkin; doimiy saqlash uchun keyin PostgreSQL ulash zarur. Manba: https://render.com/docs/free

## Obsidian telefonidan sinxronlash
Android ilovada keyingi bosqichda Obsidian vault papkasini tanlash (Storage Access Framework) va faqat `.md` fayllarni `POST /api/v1/knowledge/upload` ga yuborish funksiyasi qo'shiladi. Hozir endpoint tayyor, mobil papka tanlash UI hali ulanmagan.

API:
- `GET /health`
- `GET /api/v1/status` — Bearer token kerak
- `POST /api/v1/agent/chat` — JSON: `{"message":"...","history":[]}`
- `POST /api/v1/knowledge/upload` — multipart `files` (Markdown only)
- `GET /api/v1/lms/status`

## LMS xavfsizlik holati
`https://lms.tuit.uz` ko'rsatilgan, ammo LMS ichki sahifalari va autentifikatsiya oqimi ushbu bosqichda tekshirilmagan. Shu sabab login paroli, cookie yoki CAPTCHA avtomatlashtirilmaydi. LMS adapteri hozircha o'chirilgan. Keyingi bosqich: foydalanuvchi LMS'ga o'zi kiradi, tegishli sahifalar/HTML tuzilmasi ko'rib chiqiladi, so'ng faqat o'qish rejimidagi connector yoziladi.

Oldindan kelishilgan cheklovlar:
- LMS'ni har 3 soatda faqat o'qish.
- Baholar va topshiriqlardagi o'zgarishlar haqida xabar.
- Deadline eslatmalari: 3 kun, 1 kun, 3 soat oldin.
- LMS'ga topshiriq yuklamaslik va baholarni o'zgartirmaslik.
- CAPTCHA yoki login xatosida to'xtash va foydalanuvchiga xabar berish.
- Sirlarni GitHub kodiga emas, Render Environment'ga joylash.
