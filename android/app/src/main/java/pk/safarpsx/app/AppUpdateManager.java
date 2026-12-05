package pk.safarpsx.app;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.os.Build;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;

final class AppUpdateManager {
    private static final String RELEASE_LATEST_URL =
            "https://github.com/sulmankhanpubg0070-bit/safar-psx/releases/latest";
    private static final String RELEASE_TAG_PATH_PREFIX =
            "/sulmankhanpubg0070-bit/safar-psx/releases/tag/";
    private static final String RELEASE_DOWNLOAD_PREFIX =
            "https://github.com/sulmankhanpubg0070-bit/safar-psx/releases/download/";
    private static final String APK_ASSET_NAME = "app-release.apk";
    private static final long MAX_APK_SIZE = 50L * 1024 * 1024;
    private static final int MAX_CHECKSUM_SIZE = 128;

    private AppUpdateManager() {}

    static UpdateInfo checkForUpdate(String currentVersion) throws IOException {
        HttpURLConnection connection = openConnection(new URL(RELEASE_LATEST_URL));
        String version;
        String tag;
        try {
            int status = connection.getResponseCode();
            if (status != HttpURLConnection.HTTP_OK) {
                throw new IOException("GitHub release page returned HTTP " + status + ".");
            }

            URL latestUrl = connection.getURL();
            String path = latestUrl.getPath();
            if (!"github.com".equalsIgnoreCase(latestUrl.getHost())
                    || !path.startsWith(RELEASE_TAG_PATH_PREFIX)) {
                throw new IOException("Could not identify the latest Safar PSX release.");
            }
            tag = path.substring(RELEASE_TAG_PATH_PREFIX.length());
            if (tag.endsWith("/")) tag = tag.substring(0, tag.length() - 1);
            version = tag.replaceFirst("^[vV]", "");
            versionParts(version);
            if (compareVersions(version, currentVersion) <= 0) return null;
        } finally {
            connection.disconnect();
        }

        String downloadUrl = RELEASE_DOWNLOAD_PREFIX + tag + "/" + APK_ASSET_NAME;
        String checksum = fetchSha256(downloadUrl + ".sha256");
        return new UpdateInfo(version, downloadUrl, checksum);
    }

    static File downloadAndVerify(Context context, UpdateInfo update) throws IOException {
        HttpURLConnection connection = openConnection(new URL(update.downloadUrl));
        File apk = new File(context.getCacheDir(), "safar-psx-update.apk");
        boolean verified = false;
        try {
            int status = connection.getResponseCode();
            if (status != HttpURLConnection.HTTP_OK) {
                throw new IOException("APK download returned HTTP " + status + ".");
            }

            MessageDigest digest = sha256();
            long totalBytes = 0;
            try (InputStream input = connection.getInputStream();
                 FileOutputStream output = new FileOutputStream(apk, false)) {
                byte[] buffer = new byte[8192];
                int count;
                while ((count = input.read(buffer)) != -1) {
                    totalBytes += count;
                    if (totalBytes > MAX_APK_SIZE) throw new IOException("APK is larger than expected.");
                    digest.update(buffer, 0, count);
                    output.write(buffer, 0, count);
                }
                output.flush();
            }

            if (totalBytes == 0 || !toHex(digest.digest()).equalsIgnoreCase(update.sha256)) {
                throw new IOException("Downloaded APK failed its integrity check.");
            }
            verified = true;
            return apk;
        } finally {
            connection.disconnect();
            if (!verified && apk.exists() && !apk.delete()) {
                Log.w("SafarPSX", "Could not remove incomplete update download.");
            }
        }
    }

    static void install(Activity activity, File apk) throws IOException {
        PackageInstaller installer = activity.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams params =
                new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        params.setAppPackageName(activity.getPackageName());
        int sessionId = installer.createSession(params);

        try (PackageInstaller.Session session = installer.openSession(sessionId)) {
            try (InputStream input = new FileInputStream(apk);
                 OutputStream output = session.openWrite("base.apk", 0, apk.length())) {
                byte[] buffer = new byte[8192];
                int count;
                while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
                session.fsync(output);
            }

            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) flags |= PendingIntent.FLAG_MUTABLE;
            PendingIntent callback = PendingIntent.getBroadcast(
                    activity,
                    sessionId,
                    new Intent(activity, UpdateInstallReceiver.class),
                    flags
            );
            session.commit(callback.getIntentSender());
        } catch (IOException error) {
            abandonSession(installer, sessionId);
            throw error;
        } catch (RuntimeException error) {
            abandonSession(installer, sessionId);
            throw new IOException("Could not start the Android installer.", error);
        }
    }

    private static HttpURLConnection openConnection(URL url) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(30000);
        connection.setInstanceFollowRedirects(true);
        connection.setUseCaches(false);
        connection.setRequestProperty("User-Agent", "SafarPSX-Android");
        return connection;
    }

    private static String fetchSha256(String url) throws IOException {
        HttpURLConnection connection = openConnection(new URL(url));
        try {
            int status = connection.getResponseCode();
            if (status != HttpURLConnection.HTTP_OK) {
                throw new IOException("APK checksum download returned HTTP " + status + ".");
            }
            String checksum = readText(connection.getInputStream(), MAX_CHECKSUM_SIZE).trim();
            if (!checksum.matches("(?i)^[0-9a-f]{64}$")) {
                throw new IOException("APK checksum file is invalid.");
            }
            return checksum;
        } finally {
            connection.disconnect();
        }
    }

    private static String readText(InputStream input, int maxBytes) throws IOException {
        try (InputStream source = input; ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = source.read(buffer)) != -1) {
                if (output.size() + count > maxBytes) throw new IOException("GitHub response is too large.");
                output.write(buffer, 0, count);
            }
            return new String(output.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private static int compareVersions(String left, String right) throws IOException {
        String[] leftParts = versionParts(left);
        String[] rightParts = versionParts(right);
        for (int i = 0; i < Math.max(leftParts.length, rightParts.length); i++) {
            int a = i < leftParts.length ? Integer.parseInt(leftParts[i]) : 0;
            int b = i < rightParts.length ? Integer.parseInt(rightParts[i]) : 0;
            if (a != b) return Integer.compare(a, b);
        }
        return 0;
    }

    private static String[] versionParts(String version) throws IOException {
        if (version == null || !version.matches("\\d+(\\.\\d+)*")) {
            throw new IOException("Release version is invalid.");
        }
        return version.split("\\.");
    }

    private static MessageDigest sha256() throws IOException {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException error) {
            throw new IOException("SHA-256 is unavailable.", error);
        }
    }

    private static String toHex(byte[] bytes) {
        StringBuilder value = new StringBuilder(bytes.length * 2);
        for (byte item : bytes) value.append(String.format(Locale.US, "%02x", item & 0xff));
        return value.toString();
    }

    private static void abandonSession(PackageInstaller installer, int sessionId) {
        try {
            installer.abandonSession(sessionId);
        } catch (RuntimeException error) {
            android.util.Log.w("SafarPSX", "Could not abandon failed update session.", error);
        }
    }

    static final class UpdateInfo {
        final String version;
        final String downloadUrl;
        final String sha256;

        UpdateInfo(String version, String downloadUrl, String sha256) {
            this.version = version;
            this.downloadUrl = downloadUrl;
            this.sha256 = sha256;
        }
    }
}
