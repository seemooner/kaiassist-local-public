package io.github.seemooner.kaiassistlocal;

import java.util.List;

/** Selects a unique candidate from a snapshot without consuming or dispatching an action. */
public final class MicCandidateSelector {
    private MicCandidateSelector() {}

    /** Anonymous node attributes only; no handle to an Android node. */
    public static final class Candidate {
        private final String pkg;
        private final String description;
        private final boolean visible;
        private final boolean enabled;
        private final boolean clickable;
        private final boolean password;

        public Candidate(String pkg, String description, boolean visible, boolean enabled,
                         boolean clickable, boolean password) {
            this.pkg = pkg;
            this.description = description;
            this.visible = visible;
            this.enabled = enabled;
            this.clickable = clickable;
            this.password = password;
        }
    }

    /** Returns the original index, or -1 when there is no unique eligible candidate. */
    public static int select(List<Candidate> candidates) {
        if (candidates == null) return -1;
        int selected = -1;
        int index = 0;
        for (Candidate candidate : candidates) {
            if (isEligible(candidate)) {
                if (selected >= 0) return -1;
                selected = index;
            }
            index++;
        }
        return selected;
    }

    private static boolean isEligible(Candidate candidate) {
        if (candidate == null || !candidate.visible || !candidate.enabled
                || !candidate.clickable || candidate.password) return false;
        // Match MicPolicy's allowlist without accessing its activation state.
        if (!"com.google.android.googlequicksearchbox".equals(candidate.pkg)
                && !"com.google.android.apps.bard".equals(candidate.pkg)) return false;
        String description = candidate.description;
        return "麦克风".equals(description) || "语音输入".equals(description)
                || "Microphone".equalsIgnoreCase(description)
                || "Voice input".equalsIgnoreCase(description);
    }
}
