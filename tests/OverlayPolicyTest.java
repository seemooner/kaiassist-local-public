package io.github.seemooner.kaiassistlocal;

public final class OverlayPolicyTest {
    public static void main(String[] args) {
        assert OverlayPolicy.supported(36,"V2307A",false);
        assert !OverlayPolicy.supported(36,"V2307A",true);
        assert !OverlayPolicy.supported(35,"V2307A",false);
        assert !OverlayPolicy.supported(37,"V2307A",false);
        assert !OverlayPolicy.supported(36,null,false);
        assert !OverlayPolicy.supported(36,"other",false);
        for (int mask=0;mask<256;mask++) assert OverlayPolicy.voiceOnly(mask,4,1,2)==(mask==4);
        assert !OverlayPolicy.voiceOnly(5,5,1,2);
        System.out.println("Voice overlay guard checks passed");
    }
}
