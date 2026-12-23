package io.github.seemooner.kaiassistlocal;

public final class ErrorHistoryTest {
    public static void main(String[] args) {
        long week = 604800000L;
        String mixed = "0:VOICE\n1:PHOTO\n2:SEARCH\n3:com.private.bank\n4:PHOTO extra\n"
                + "9999999999999999999:VOICE\n604800001:PHOTO\n";
        assert ErrorHistory.update(mixed,week,null).equals("1:PHOTO\n2:SEARCH\n");
        assert ErrorHistory.update(null,1,ErrorHistory.Kind.VOICE).equals("1:VOICE\n");
        assert ErrorHistory.update("x".repeat(4097),1,null).isEmpty();
        String rows = "";
        for (int i=0;i<160;i++) rows = ErrorHistory.update(rows,i,ErrorHistory.Kind.SEARCH);
        assert rows.startsWith("32:SEARCH\n") && rows.endsWith("159:SEARCH\n");
        assert rows.split("\n").length==128;
        assert ErrorHistory.update(rows,week+159,null).isEmpty();
        assert ErrorHistory.update(rows,-1,null).isEmpty();
        System.out.println("Error history filtering and bounds passed");
    }
}
