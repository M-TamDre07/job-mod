# Build dan publikasi rilis

## Build lokal
Gunakan JDK 17 dan Gradle 8.8. Model intent dibuat dari data latih:

```bash
python -m pip install -r requirements-dev.txt
python tools/train_intent.py
gradle clean test build
bash tools/package_release.sh
```

Hasil paket ada di `dist/`. Verifikasi dengan `cd dist && sha256sum -c SHA256SUMS.txt`.

## GitHub Actions
Workflow `.github/workflows/build.yml` menjalankan setup Java/Python, pembuatan `intent.bin`, unit test, build Fabric, pembuatan paket JAR dan SHA-256. Artifact Actions berlaku 14 hari. File pada halaman Releases disimpan sebagai aset rilis.

## Membuat rilis
Setelah build dan tes berhasil serta pengujian game dilakukan:
1. Perbarui `mod_version` di `gradle.properties`.
2. Perbarui `CHANGELOG.md`.
3. Commit perubahan ke `main`.
4. Buat tag versi, misalnya `v1.0.0-beta.1`, lalu push tag tersebut.

Workflow menunggu job verifikasi lulus sebelum menerbitkan release. Tag dengan tanda hubung diterbitkan sebagai pre-release.


## Publikasi versi beta

Workflow verifikasi juga mendukung branch rilis bernama `v*`. Untuk menerbitkan beta pertama, branch `v1.0.1-beta.1` dapat dibuat dari commit yang sudah siap; push commit baru pada branch tersebut memicu CI. Setelah job verifikasi berhasil, job publikasi membuat tag versi yang sama serta GitHub Release berisi JAR, source JAR, checksum, README, changelog, dan lisensi. Nama versi bertanda hubung ditandai sebagai pre-release.

Jangan memindahkan branch rilis selama pipeline berjalan. Selalu periksa aset pada halaman Releases dan cocokkan checksum setelah penerbitan.
