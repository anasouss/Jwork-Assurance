import type { ExpoConfig } from 'expo/config';

const projectId = '707ac672-852a-4527-9445-fb6af4fa8177';
const productMark = './assets/product-mark.png';

const config: ExpoConfig = {
  name: 'Skay Assurance',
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

export default config;
