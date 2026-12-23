package io.github.seemooner.kaiassistlocal;

import java.util.Map;
import java.util.Set;

final class PublishedPins {
    static final Map<String,Set<String>> ALL = Map.of(
        // gemini.google.com/.well-known/assetlinks.json 2026-12-16
        "com.google.android.googlequicksearchbox", Set.of(
            "f0fd6c5b410f25cb25c3b53346c8972fae30f8ee7411df910480ad6b2d60db83",
            "1975b2f17177bc89a5dff31f9e64a6cae281a53dc1d1d59b1d147fe1c82afa00"),
        // gemini.google.com/.well-known/assetlinks.json 2026-12-16
        "com.google.android.apps.bard", Set.of(
            "f0fd6c5b410f25cb25c3b53346c8972fae30f8ee7411df910480ad6b2d60db83",
            "1975b2f17177bc89a5dff31f9e64a6cae281a53dc1d1d59b1d147fe1c82afa00",
            "997c9c5d63e84a5024f308a615c4e4a87773a52073b0e1547a4d3b8b1081efa7",
            "28a802aa601ec32821803f2f1a4d4879fc7bdde60a7a3eb715685f91029a8409"),
        // openai.com/.well-known/assetlinks.json 2026-12-16
        "com.openai.chatgpt", Set.of(
            "b24f4bfbb3cf293f938703b9d87027c1102cc36dc4fa206910e08927db40473c"),
        // RikkaApps/Shizuku GitHub release v13.6.0, apksigner verify
        "moe.shizuku.privileged.api", Set.of(
            "268b5590e868fb08bae7e0ac413564cd1ff88f5ccff74af9dbd0dc918e30db30"));
}
