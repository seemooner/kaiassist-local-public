package io.github.seemooner.kaiassistlocal;

import io.github.seemooner.kaiassistlocal.CircleSourcePolicy.Decision;
import io.github.seemooner.kaiassistlocal.CircleSourcePolicy.Entry;
import io.github.seemooner.kaiassistlocal.CircleSourcePolicy.SourceVerdict;

public final class CircleSourcePolicyTest {
    private static int checks;

    private static void check(boolean value, String label) {
        checks++;
        if (!value) throw new AssertionError("CircleSourcePolicyTest failed [" + checks + "]: " + label);
    }

    public static void main(String[] args) {
        boolean[] bools = {false, true};
        Entry[] entries = Entry.values();
        SourceVerdict[] verdicts = {SourceVerdict.SAFE, SourceVerdict.BLOCKED, SourceVerdict.UNKNOWN, null};

        // Exhaustive Phase 1 matrix
        check(CircleSourcePolicy.phase1(null, true, false, false, true) == Decision.ABORT_LOCKED, "null entry p1");
        for (Entry e : entries) {
            for (boolean unlocked : bools) {
                for (boolean hasBlocked : bools) {
                    for (boolean askTile : bools) {
                        for (boolean probeAvail : bools) {
                            Decision d = CircleSourcePolicy.phase1(e, unlocked, hasBlocked, askTile, probeAvail);
                            Decision expected;
                            if (!unlocked) {
                                expected = Decision.ABORT_LOCKED;
                            } else if (e == Entry.DOUBLE_POWER) {
                                expected = Decision.REQUIRE_CONFIRM_ONCE;
                            } else if (e == Entry.PILL || e == Entry.VTOUCH) {
                                expected = probeAvail ? Decision.ALLOW : Decision.BLOCK_UNKNOWN_STRICT;
                            } else if (askTile || (hasBlocked && !probeAvail)) {
                                expected = Decision.REQUIRE_CONFIRM_ONCE;
                            } else {
                                expected = Decision.ALLOW;
                            }
                            check(d == expected, "p1 " + e + " u=" + unlocked + " b=" + hasBlocked + " a=" + askTile + " p=" + probeAvail);
                        }
                    }
                }
            }
        }

        // Exhaustive Phase 2 matrix + hard invariants
        check(CircleSourcePolicy.phase2(null, SourceVerdict.SAFE, true, true, false, false, true) == Decision.ABORT_LOCKED, "null entry p2");
        for (Entry e : entries) {
            for (SourceVerdict v : verdicts) {
                for (boolean unlocked : bools) {
                    for (boolean ticketValid : bools) {
                        for (boolean hasBlocked : bools) {
                            for (boolean askTile : bools) {
                                for (boolean confirmed : bools) {
                                    Decision d = CircleSourcePolicy.phase2(
                                            e, v, unlocked, ticketValid, hasBlocked, askTile, confirmed);
                                    SourceVerdict norm = v == null ? SourceVerdict.UNKNOWN : v;
                                    Decision expected;
                                    if (!unlocked) {
                                        expected = Decision.ABORT_LOCKED;
                                    } else if (!ticketValid) {
                                        expected = Decision.ABORT_EXPIRED_OR_MISMATCH;
                                    } else if (norm == SourceVerdict.BLOCKED) {
                                        expected = Decision.BLOCK_BLACKLIST;
                                    } else if (e == Entry.DOUBLE_POWER) {
                                        expected = confirmed ? Decision.ALLOW : Decision.ABORT_EXPIRED_OR_MISMATCH;
                                    } else if (e == Entry.PILL || e == Entry.VTOUCH) {
                                        expected = norm == SourceVerdict.SAFE ? Decision.ALLOW : Decision.BLOCK_UNKNOWN_STRICT;
                                    } else if (askTile && !confirmed) {
                                        expected = Decision.ABORT_EXPIRED_OR_MISMATCH;
                                    } else if (norm == SourceVerdict.SAFE || !hasBlocked || confirmed) {
                                        expected = Decision.ALLOW;
                                    } else {
                                        expected = Decision.BLOCK_UNKNOWN_STRICT;
                                    }
                                    check(d == expected, "p2 " + e + " v=" + v + " u=" + unlocked
                                            + " t=" + ticketValid + " b=" + hasBlocked + " a=" + askTile + " c=" + confirmed);
                                    // Hard invariant: BLOCKED must never be allowed, even after confirmation.
                                    if (unlocked && ticketValid && norm == SourceVerdict.BLOCKED) {
                                        check(d != Decision.ALLOW, "blocked never allowed");
                                    }
                                    // Hard invariant: TILE + blocklist + UNKNOWN + unconfirmed never executes silently.
                                    if (e == Entry.TILE && hasBlocked && norm == SourceVerdict.UNKNOWN && !confirmed) {
                                        check(d != Decision.ALLOW, "tile unknown unconfirmed never allowed");
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Key business scenarios
        check(CircleSourcePolicy.phase1(Entry.TILE, true, true, false, false) == Decision.REQUIRE_CONFIRM_ONCE,
                "legacy migration requires confirm when blocklist non-empty and probe unavailable");
        check(CircleSourcePolicy.phase2(Entry.TILE, SourceVerdict.UNKNOWN, true, true, true, false, true) == Decision.ALLOW,
                "v1.1 independent tile preserved after single-use confirmation");
        check(CircleSourcePolicy.phase1(Entry.TILE, true, true, false, true) == Decision.ALLOW,
                "tile proceeds to T-0 check when probe available");
        check(CircleSourcePolicy.phase2(Entry.TILE, SourceVerdict.SAFE, true, true, true, false, false) == Decision.ALLOW,
                "tile allows known safe app without extra prompt");
        check(CircleSourcePolicy.phase2(Entry.TILE, SourceVerdict.BLOCKED, true, true, true, false, true) == Decision.BLOCK_BLACKLIST,
                "tile hard-blocks blacklisted app even if confirmed");
        check(CircleSourcePolicy.phase2(Entry.TILE, SourceVerdict.UNKNOWN, true, true, true, false, false) == Decision.BLOCK_UNKNOWN_STRICT,
                "tile aborts when T-0 probe degrades to unknown with blocklist configured");

        // Helper & copy checks
        check(!CircleSourcePolicy.requiresConfirmWhenUnknown(false, false), "no confirm when empty and pref off");
        check(CircleSourcePolicy.requiresConfirmWhenUnknown(true, false), "confirm when blocklist configured");
        check(CircleSourcePolicy.requiresConfirmWhenUnknown(false, true), "confirm when askTile on");
        check(CircleSourcePolicy.confirmMessage(Entry.TILE, true, false).contains("无障碍未连接"), "tile unknown message");
        check(!CircleSourcePolicy.confirmMessage(Entry.TILE, false, false).contains("无障碍未连接"), "tile normal message");
        check(CircleSourcePolicy.confirmMessage(Entry.DOUBLE_POWER, true, false).contains("无法自动核对排除名单"), "power unknown message");
        check(!CircleSourcePolicy.confirmMessage(Entry.DOUBLE_POWER, true, true).contains("无法自动核对排除名单"), "power probed message");

        // LaunchTicket entry & confirmation binding
        LaunchTicket ticket = new LaunchTicket();
        long tileId = ticket.begin(100, Entry.TILE, false);
        check(ticket.current(tileId, 450, Entry.TILE, false), "tile ticket valid");
        check(!ticket.current(tileId, 450, Entry.TILE, true), "unconfirmed rejected when confirmation required");
        check(!ticket.current(tileId, 450, Entry.DOUBLE_POWER, false), "cross-entry mismatch rejected");
        check(!ticket.current(tileId, 701, Entry.TILE, false), "expired >600ms rejected");
        check(!ticket.current(tileId, 99, Entry.TILE, false), "backwards clock rejected");
        check(!ticket.consume(tileId, 450, Entry.DOUBLE_POWER, false, true), "consume wrong entry fails and clears");
        check(!ticket.current(tileId, 450, Entry.TILE, false), "cleared after rejected consume");

        long powerId = ticket.begin(200, Entry.DOUBLE_POWER, true);
        check(ticket.current(powerId, 550, Entry.DOUBLE_POWER, true), "confirmed power ticket valid");
        check(!ticket.consume(powerId, 550, Entry.TILE, true, true), "power ticket rejects tile consume");

        long fresh = ticket.begin(300, Entry.TILE, true);
        long superseded = ticket.begin(310, Entry.TILE, false);
        check(!ticket.current(fresh, 320, Entry.TILE, true), "superseded ticket rejected");
        check(ticket.consume(superseded, 610, Entry.TILE, false, true), "newest ticket consumes once");
        check(!ticket.consume(superseded, 610, Entry.TILE, false, true), "double consume rejected");

        long cancelled = ticket.begin(400, Entry.TILE, true);
        ticket.cancel();
        check(!ticket.current(cancelled, 410, Entry.TILE, true), "cancelled ticket rejected");

        System.out.println("CircleSourcePolicyTest: " + checks + " checks passed");
    }
}
