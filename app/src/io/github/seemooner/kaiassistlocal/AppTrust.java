package io.github.seemooner.kaiassistlocal;

import android.content.Context;
import android.content.pm.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;

final class AppTrust {
    static final String GOOGLE = "com.google.android.googlequicksearchbox";
    static final String GEMINI = "com.google.android.apps.bard";
    static final String CHAT = "com.openai.chatgpt";

    static String digest(MessageDigest sha, Signature cert) {
        StringBuilder hex = new StringBuilder(64);
        for (byte b : sha.digest(cert.toByteArray())) {
            hex.append(Character.forDigit((b >> 4) & 15,16)).append(Character.forDigit(b & 15,16));
        }
        return hex.toString();
    }

    static boolean trusted(Context context,String pkg) {
        return trusted(context,pkg,-1);
    }

    static boolean trusted(Context context,String pkg,int requiredUid) {
        if (pkg == null || !PublishedPins.ALL.containsKey(pkg)) return false;
        try {
            PackageInfo info = context.getPackageManager().getPackageInfo(pkg,PackageManager.GET_SIGNING_CERTIFICATES);
            if (!pkg.equals(info.packageName) || info.applicationInfo == null || !info.applicationInfo.enabled
                    || (requiredUid >= 0 && requiredUid != info.applicationInfo.uid)
                    || info.signingInfo == null) return false;
            Signature[] current = info.signingInfo.getApkContentsSigners();
            // Published fingerprints are alternatives, not a documented joint-signature set.
            if (info.signingInfo.hasMultipleSigners() || current == null || current.length != 1) return false;
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            if (current[0] == null) return false;
            String signer = digest(sha,current[0]);
            if (SignerPolicy.trusted(pkg,PublishedPins.ALL,Set.of(signer))) return true;
            if (!GOOGLE.equals(pkg) || !info.signingInfo.hasPastSigningCertificates()) return false;
            Signature[] history = info.signingInfo.getSigningCertificateHistory();
            if (history == null) return false;
            List<String> chain = new ArrayList<>();
            for (Signature cert : history) {
                if (cert == null) return false;
                chain.add(digest(sha,cert));
            }
            return SignerPolicy.googleRotation(pkg,signer,chain);
        } catch (PackageManager.NameNotFoundException | NoSuchAlgorithmException | RuntimeException unavailable) {
            return false;
        }
    }
}
