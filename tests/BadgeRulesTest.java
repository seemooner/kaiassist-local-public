package io.github.seemooner.kaiassistlocal;

import java.util.Set;

public class BadgeRulesTest {
    public static void main(String[] args) {
        String pkg = "com.example.chat";
        Set<String> selected = Set.of(pkg);
        for (int i=0;i<16;i++)
            assert BadgeRules.eligible(selected,pkg,(i&1)!=0,(i&2)!=0,(i&4)!=0,(i&8)!=0) == (i==1);
        assert !BadgeRules.eligible(selected,pkg+".other",true,false,false,false);
        assert !BadgeRules.eligible(null,pkg,true,false,false,false);
        assert !BadgeRules.eligible(Set.of(),pkg,true,false,false,false);
        BadgeCounter count = new BadgeCounter();
        count.update("a",pkg,BadgeRules.eligible(selected,pkg,true,false,false,false));
        assert count.count(pkg)==1;
        count.update("a",pkg,BadgeRules.eligible(selected,pkg,true,false,true,false));
        assert count.count(pkg)==0;
        System.out.println("Badge filter tests passed");
    }
}
