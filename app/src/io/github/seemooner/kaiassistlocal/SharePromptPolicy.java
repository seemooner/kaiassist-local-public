package io.github.seemooner.kaiassistlocal;

/** Pure policy for Gemini photo-edit prompt presets, completeness, and overwrite guards. */
final class SharePromptPolicy {
    static final String[][] TOOLS = {
        {"智能消除", "请移除画面中的指定物体，自然补全背景。需要移除的是"},
        {"消除路人", "请移除背景中的路人，保留主体，自然补全背景。"},
        {"背景替换", "请保留主体和边缘细节，匹配环境光。将背景换成"},
        {"局部重绘", "请只修改指定区域，保持其他区域不变。具体要求是"},
        {"老照片修复", "请修复划痕、污渍和褪色，保留人物原貌和年代感。"},
        {"照片增强", "请自然改善曝光、色彩和清晰度，保留真实纹理。"},
        {"风格转换", "请保留人物特征和原构图，将图片转换为"},
        {"智能扩图", "请自然延伸画面边缘，保持原图内容和透视关系。"},
        {"自定义修图", ""}
    };

    private SharePromptPolicy() {}

    static String[] names() {
        String[] result = new String[TOOLS.length];
        for (int i = 0; i < TOOLS.length; i++) result[i] = TOOLS[i][0];
        return result;
    }

    static int clampIndex(int index) {
        return (index < 0 || index >= TOOLS.length) ? 1 : index;
    }

    static boolean isIncomplete(String prompt) {
        String text = prompt == null ? "" : prompt.trim();
        return text.isEmpty()
                || text.equals(TOOLS[0][1])
                || text.equals(TOOLS[2][1])
                || text.equals(TOOLS[3][1])
                || text.equals(TOOLS[6][1]);
    }

    static boolean needsOverwriteConfirm(String currentText, int currentPreset, int targetPreset) {
        if (targetPreset == currentPreset) return false;
        String text = currentText == null ? "" : currentText.trim();
        if (text.isEmpty()) return false;
        String base = TOOLS[clampIndex(currentPreset)][1].trim();
        return !text.equals(base);
    }
}
