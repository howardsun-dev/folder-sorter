# Folder Sorter

Android app (Android 7+, built for Android 11+) that sorts the files in Download and any other folders you add
into category subfolders by file extension, when you tap **Sort now**.

- Default categories: Images, Videos, Audio, Documents, Archives, APKs; unmatched files go to Other.
- Edit categories and extensions in **Edit categories**.
- Name clashes are never overwritten: the moved file becomes `name (1).ext`.
- Hidden files, unfinished downloads (.crdownload, .part, .tmp…) and existing subfolders are left alone.
- On Android 11+ it asks for "All files access" once.

## Download
Grab the latest APK from the [Releases](../../releases) page.

## Build
On Ubuntu/Debian:

    sudo apt install aapt dalvik-exchange apksigner zipalign android-sdk-platform-23
    ./build.sh

The first build creates `keystore.jks`, a local signing key. It is git-ignored; keep it safe.

## Automatic builds
GitHub Actions builds the APK on every push (download it from the run's Artifacts).
Pushing a tag like `v1.2` also publishes a GitHub Release with the APK attached.

To sign CI builds with your own key, add two repository secrets:
- `KEYSTORE_BASE64`: output of `base64 -w0 keystore.jks`
- `KEYSTORE_PASSWORD`: the keystore password

## License
MIT. See [LICENSE](LICENSE).
