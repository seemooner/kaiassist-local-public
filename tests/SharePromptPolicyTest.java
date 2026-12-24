package io.github.seemooner.kaiassistlocal;

public final class SharePromptPolicyTest {
    private static int checks;

    private static void check(boolean ok, String msg) {
        checks++;
        if (!ok) throw new AssertionError(msg);
    }

    public static void main(String[] args) {
        check(SharePromptPolicy.TOOLS.length == 9, "9 presets expected");
        check(SharePromptPolicy.names().length == 9, "9 names expected");
        check(SharePromptPolicy.clampIndex(-1) == 1 && SharePromptPolicy.clampIndex(99) == 1, "clamp invalid");
        check(SharePromptPolicy.clampIndex(4) == 4, "clamp valid");

        // Incomplete checks
        check(SharePromptPolicy.isIncomplete(null), "null incomplete");
        check(SharePromptPolicy.isIncomplete("   "), "blank incomplete");
        for (int idx : new int[]{0, 2, 3, 6}) {
            check(SharePromptPolicy.isIncomplete(SharePromptPolicy.TOOLS[idx][1]), "template incomplete " + idx);
            check(!SharePromptPolicy.isIncomplete(SharePromptPolicy.TOOLS[idx][1] + " 桌上的水杯"), "completed template " + idx);
        }
        check(!SharePromptPolicy.isIncomplete(SharePromptPolicy.TOOLS[1][1]), "complete preset 1");
        check(!SharePromptPolicy.isIncomplete(SharePromptPolicy.TOOLS[4][1]), "complete preset 4");

        // Overwrite confirmation checks
        check(!SharePromptPolicy.needsOverwriteConfirm(SharePromptPolicy.TOOLS[1][1], 1, 1), "same preset");
        check(!SharePromptPolicy.needsOverwriteConfirm(SharePromptPolicy.TOOLS[1][1], 1, 4), "unchanged preset");
        check(!SharePromptPolicy.needsOverwriteConfirm("   ", 1, 4), "blank text");
        check(!SharePromptPolicy.needsOverwriteConfirm(null, 8, 1), "null text");
        check(SharePromptPolicy.needsOverwriteConfirm("自定义内容", 8, 1), "custom draft needs confirm");
        check(SharePromptPolicy.needsOverwriteConfirm(SharePromptPolicy.TOOLS[1][1] + "并提亮", 1, 4), "edited preset needs confirm");
        check(SharePromptPolicy.needsOverwriteConfirm("  " + SharePromptPolicy.TOOLS[0][1] + "路灯  ", 0, 5), "filled template needs confirm");

        System.out.println("SharePromptPolicyTest: " + checks + " checks passed");
    }
}
