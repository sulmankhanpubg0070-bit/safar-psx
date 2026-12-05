package pk.safarpsx.app;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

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
    private static final String RELEASE_API_URL =
            "https://api.github.com/repos/sulmankhanpubg0070-bit/safar-psx/releases/latest";
    private static final String RELEASE_DOWNLOAD_PREFIX =
            "https://github.com/sulmankhanpubg0070-bit/safar-psx/releases/download/";
    private static final long MAX_APK_SIZE = 50L * 1024 * 1024;
    private static final int MAX_API_RESPONSE_SIZE = 1024 * 1024;

    private AppUpdateManager() {}

    static UpdateInfo checkForUpdate(String currentVersion) throws IOException, JSONException {
        HttpURLConnection connection = openConnection(new URL(RELEASE_API_URL));
        connection.setRequestProperty("Accept", "application/vnd.github+json");
        connection.setRequestProperty("X-GitHub-Api-Version", "2022-11-28");
        try {
            int status = connection.getResponseCode();
            if (status != HttpURLConnection.HTTP_OK) {
                throw new IOException("GitHub release check returned HTTP " + status + ".");
            }

            JSONObject release = new JSONObject(readText(connection.getInputStream(), MAX_API_RESPONSE_SIZE));
            String tag = release.optString("tag_name", "");
            String version = tag.replaceFirst("^[vV]", "");
            if (compareVersions(version, currentVersion) <= 0) return null;

            JSONArray assets = release.optJSONArray("assets");
            if (assets == null) throw new IOException("GitHub release has no assets.");
            for (int i = 0; i < assets.length(); i++) {
                JSONObject asset = assets.getJSONObject(i);
                String name = asset.optString("name", "");
                if (!name.toLowerCase(Locale.US).endsWith(".apk")) continue;

                String url = asset.optString("browser_download_url", "");
                if (!url.startsWith(RELEASE_DOWNLOAD_PREFIX)) {
                    throw new IOException("APK download URL is not from the Safar PSX release.");
                }
                long size = asset.optLong("size", -1);
                String digest = asset.optString("digest", "");
                if (size <= 0 || size > MAX_APK_SIZE || !digest.matches("(?i)^sha256:[0-9a-f]{64}$")) {
                    throw new IOException("GitHub release APK metadata is invalid.");
                }
                return new UpdateInfo(version, url, digest.substring("sha256:".length()), size);
            }
            throw new IOException("GitHub release does not contain an APK.");
        } finally {
            connection.disconnect();
        }
    }

    static File downloadAndVerify(Context context, UpdateInfo update) throws IOException {
        HttpURLConnection connection = openConnection(new URL(update.downloadUrl));
        File apk = new File(context.getCacheDir(), "safar-psx-update.apk");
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

            if (totalBytes != update.size || !toHex(digest.digest()).equalsIgnoreCase(update.sha256)) {
                apk.delete();
                throw new IOException("Downloaded APK failed its integrity check.");
            }
            return apk;
        } finally {
            connection.disconnect();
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
        final long size;

        UpdateInfo(String version, String downloadUrl, String sha256, long size) {
            this.version = version;
            this.downloadUrl = downloadUrl;
            this.sha256 = sha256;
            this.size = size;
        }
    }
}
