import type { ExpoConfig } from 'expo/config';
import { withFinalizedMod } from 'expo/config-plugins';
import { writeFile } from 'node:fs/promises';
import { join } from 'node:path';

const projectId = '707ac672-852a-4527-9445-fb6af4fa8177';
const productMark = './assets/product-mark.png';

const config: ExpoConfig = {
  name: 'Skay',
  icon: productMark,
  slug: 'assurance-mobile',
  owner: 'tensey',
  scheme: 'assurance-mobile',
  version: '0.1.0',
  orientation: 'portrait',
  userInterfaceStyle: 'automatic',
  ios: {
    supportsTablet: false,
    bundleIdentifier: 'com.assurance.mobile',
    config: { usesNonExemptEncryption: false },
  },
  android: {
    package: 'com.assurance.mobile',
    adaptiveIcon: { foregroundImage: productMark, backgroundColor: '#ffffff' },
    allowBackup: false,
    permissions: [],
    blockedPermissions: ['android.permission.RECORD_AUDIO', 'android.permission.CAMERA'],
  },
  runtimeVersion: { policy: 'fingerprint' },
  updates: { url: `https://u.expo.dev/${projectId}`, checkAutomatically: 'ON_LOAD', fallbackToCacheTimeout: 0 },
  extra: { eas: { projectId } },
  plugins: [
    'expo-router',
    ['expo-secure-store', { faceIDPermission: 'Autoriser Skay Assurance à utiliser Face ID pour déverrouiller votre session.' }],
    ['expo-splash-screen', { image: productMark, imageWidth: 160, resizeMode: 'contain', backgroundColor: '#ffffff' }],
    ['expo-build-properties', { android: { buildArchs: ['armeabi-v7a', 'arm64-v8a'] } }],
  ],
};

export default withFinalizedMod(config, ['android', async (mod) => {
  // Offset the original mark's uneven transparent margins and keep it inside the launcher mask.
  const icon = `<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/iconBackground" />
    <foreground>
        <inset android:drawable="@mipmap/ic_launcher_foreground"
            android:insetLeft="8%" android:insetRight="14%"
            android:insetTop="11%" android:insetBottom="11%" />
    </foreground>
</adaptive-icon>
`;
  const directory = join(mod.modRequest.platformProjectRoot, 'app', 'src', 'main', 'res', 'mipmap-anydpi-v26');
  await Promise.all(['ic_launcher.xml', 'ic_launcher_round.xml'].map((name) =>
    writeFile(join(directory, name), icon, 'utf8')
  ));
  return mod;
}]);
