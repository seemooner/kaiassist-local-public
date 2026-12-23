package io.github.seemooner.kaiassistlocal;

public final class ProxyFeedbackTest {
    public static void main(String[] args) {
        ProxyFeedback f = new ProxyFeedback();
        String empty = f.message(0);
        f.record(10,"REQUEST_SENT");
        assert f.message(10).contains("等待检查");
        assert f.message(8010).contains("未确认");
        f.record(9000,"OBSERVED");
        assert f.message(9001).contains("未验证联网");
        assert f.message(128999).contains("曾检测");
        assert f.message(129000).equals(empty);
        f.record(130000,"DISPATCH_DENIED");
        assert f.message(130001).contains("启动失败");
        f.record(130002,"VPN_VISIBLE");
        assert f.message(130003).contains("未请求启动");
        f.record(130004,"BUDGET_OR_DUPLICATE");
        assert f.message(130005).contains("跳过");
        f.clear();
        assert f.message(130006).equals(empty);
        f.record(130010,"UNCONFIRMED");
        String unconfirmed = f.message(130011);
        assert unconfirmed.contains("未确认");
        assert unconfirmed.contains("OriginOS");
        assert unconfirmed.contains("后台弹出界面");
        assert unconfirmed.contains("关联启动");
        assert f.message(130009).equals(empty);
        for (long elapsed = 0; elapsed <= 600; elapsed++) {
            long delay = ProxyNetworks.delay(10,10+elapsed);
            assert delay >= 0 && delay <= 250;
            if (elapsed <= 250) assert delay == 250;
            if (elapsed <= 500) assert elapsed+delay <= 500;
            else assert delay == 0;
        }
        assert !ProxyNetworks.observationDue(10,2009);
        assert ProxyNetworks.observationDue(10,2010);
        assert ProxyNetworks.observationDue(10,7510);
        assert !ProxyNetworks.observationDue(10,7511);
        assert !ProxyNetworks.observationDue(10,9);
        assert !ProxyNetworks.observationDue(-1,2000);
        assert ProxyNetworks.delay(10,9) == 0;
        assert ProxyNetworks.delay(-1,0) == 0;
        System.out.println("Proxy feedback and 601 dispatch timing cases passed");
    }
}
