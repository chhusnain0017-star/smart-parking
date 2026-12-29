# Smartparking remote access

The Super Admin console is hosted at `/admin` and the Manager console at `/manager`. Both use Firebase Authentication; the Android app requires an authorized staff account before accessing cloud data.

## Configure accounts

1. In Firebase Console, enable **Authentication → Email/Password**.
2. Create an owner account and any staff accounts in Firebase Authentication.
3. Copy each account's Firebase UID and create a Firestore document with that UID as its document ID:
   - `admin_users/{uid}` grants full admin access to the web consoles and Android app.
   - `manager_users/{uid}` grants Manager console access and Android app access.
   - `operator_users/{uid}` grants Android app access only.
4. Remove the legacy `app_config/user_credentials` document. Do not reuse any password that was previously used by the old console.

Role documents are provisioned in Firebase Console and cannot be created or changed by the client apps.

## Roll out the authenticated Android app

The authenticated build is version 1.19 (version code 26). Build it using the existing release keystore, with its values supplied through environment variables rather than source files:

```powershell
$env:SMARTPARKING_KEYSTORE_FILE = 'C:\path\to\release.keystore'
$env:SMARTPARKING_KEYSTORE_PASSWORD = 'your-keystore-password'
$env:SMARTPARKING_KEY_ALIAS = 'your-key-alias'
$env:SMARTPARKING_KEY_PASSWORD = 'your-key-password'
.\gradlew.bat :app:assembleRelease
```

Install the new APK on every parking device and have staff sign in. Create the relevant role documents before deploying the rules. After all devices have been upgraded, disable anonymous sign-in in Firebase Authentication; older anonymous app versions will no longer be able to sync.

## Publish the consoles

Install/use the Firebase CLI, sign in, and associate this directory with the correct Firebase project:

```powershell
firebase login
firebase use --add
firebase deploy --only firestore:rules,storage,hosting
```

Firebase Hosting supplies HTTPS. Use the resulting `https://<project>.web.app/admin` URL for full admin control and `/manager` for the Manager console. Do not expose these pages through an unauthenticated server.

The Firestore and Storage rules in this project cover the collections and photo paths used by the current app. Review them against any additional collections or rules configured directly in Firebase Console before deployment. The new rules intentionally deny anonymous access.

After publishing the new APK at a stable HTTPS URL, update `app_config/update` in Firestore with version code `26`, version name `1.19`, release notes, and the APK URL so installed copies can update.

## Scope

The consoles manage the existing parking records, device access, broadcasts, and reports. The Android source does not implement parking-gate hardware controls or a remote live camera feed; those require compatible hardware integrations and additional app features.
