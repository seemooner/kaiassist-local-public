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

        // Tiny keepalive accessibility overlay policy
        check(CircleSourcePolicy.isIgnorableAccessibilityOverlay(true, true, true, true, 1260, 2800), "owned overlay always ignored");
        check(!CircleSourcePolicy.isIgnorableAccessibilityOverlay(false, true, false, false, 1, 1), "blocked 1x1 overlay never ignored");
        check(!CircleSourcePolicy.isIgnorableAccessibilityOverlay(false, false, true, false, 1, 1), "active 1x1 overlay never ignored");
        check(!CircleSourcePolicy.isIgnorableAccessibilityOverlay(false, false, false, true, 1, 1), "focused 1x1 overlay never ignored");
        check(!CircleSourcePolicy.isIgnorableAccessibilityOverlay(false, false, false, false, -1, 1), "negative width rejected");
        check(!CircleSourcePolicy.isIgnorableAccessibilityOverlay(false, false, false, false, 1, -1), "negative height rejected");
        check(CircleSourcePolicy.isIgnorableAccessibilityOverlay(false, false, false, false, 0, 0), "0x0 idle non-blocked ignored");
        check(CircleSourcePolicy.isIgnorableAccessibilityOverlay(false, false, false, false, 1, 1), "1x1 idle non-blocked ignored");
        check(CircleSourcePolicy.isIgnorableAccessibilityOverlay(false, false, false, false, 4, 4), "4x4 idle non-blocked ignored");
        check(!CircleSourcePolicy.isIgnorableAccessibilityOverlay(false, false, false, false, 5, 4), "5x4 rejected");
        check(!CircleSourcePolicy.isIgnorableAccessibilityOverlay(false, false, false, false, 4, 5), "4x5 rejected");
        check(!CircleSourcePolicy.isIgnorableAccessibilityOverlay(false, false, false, false, 1260, 2800), "fullscreen overlay rejected");

        // Bounded settle-poll retry policy
        for (Entry e : entries) {
            for (SourceVerdict v : new SourceVerdict[]{SourceVerdict.SAFE, SourceVerdict.BLOCKED, SourceVerdict.UNKNOWN}) {
                for (boolean retryable : bools) {
                    for (boolean unlocked : bools) {
                        for (boolean ticketValid : bools) {
                            for (boolean hasBlocked : bools) {
                                for (boolean confirmed : bools) {
                                    for (boolean probeAvail : bools) {
                                        for (int attempt : new int[]{0, 1, 2, 4, 5, 6}) {
                                            boolean got = CircleSourcePolicy.shouldRetryUnknown(
                                                    e, v, retryable, unlocked, ticketValid, hasBlocked, confirmed, probeAvail, attempt);
                                            boolean want = e == Entry.TILE
                                                    && v == SourceVerdict.UNKNOWN
                                                    && retryable && unlocked && ticketValid && hasBlocked
                                                    && !confirmed && probeAvail && attempt >= 1 && attempt < 5;
                                            check(got == want, "retry " + e + " v=" + v + " r=" + retryable
                                                    + " u=" + unlocked + " t=" + ticketValid + " b=" + hasBlocked
                                                    + " c=" + confirmed + " p=" + probeAvail + " a=" + attempt);
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        check(!CircleSourcePolicy.shouldRetryUnknown(Entry.TILE, SourceVerdict.UNKNOWN, false, true, true, true, false, true, 1),
                "non-retryable IME never retries");
        check(!CircleSourcePolicy.shouldRetryUnknown(Entry.TILE, SourceVerdict.BLOCKED, true, true, true, true, false, true, 1),
                "blocked verdict never retries");
        check(!CircleSourcePolicy.shouldRetryUnknown(Entry.DOUBLE_POWER, SourceVerdict.UNKNOWN, true, true, true, true, false, true, 1),
                "double power never retries");

        // Per-entry ticket TTL and LaunchTicket maxAgeMs overloads
        check(CircleSourcePolicy.ticketMaxAgeMs(Entry.TILE) == 1200L, "tile TTL 1200ms");
        check(CircleSourcePolicy.ticketMaxAgeMs(Entry.DOUBLE_POWER) == LaunchTicket.MAX_AGE_MS, "power TTL 600ms");
        check(CircleSourcePolicy.ticketMaxAgeMs(Entry.PILL) == LaunchTicket.MAX_AGE_MS, "pill TTL 600ms");
        check(CircleSourcePolicy.ticketMaxAgeMs(Entry.VTOUCH) == LaunchTicket.MAX_AGE_MS, "vtouch TTL 600ms");
        check(CircleSourcePolicy.ticketMaxAgeMs(null) == LaunchTicket.MAX_AGE_MS, "null TTL 600ms");

        long ttlId = ticket.begin(1000, Entry.TILE, false);
        check(!ticket.current(ttlId, 1601, Entry.TILE, false), "default 600ms overload still expires at 601ms");
        check(ticket.current(ttlId, 1950, Entry.TILE, false, CircleSourcePolicy.CIRCLE_TICKET_MAX_AGE_MS), "tile TTL valid at 950ms");
        check(ticket.current(ttlId, 2200, Entry.TILE, false, CircleSourcePolicy.CIRCLE_TICKET_MAX_AGE_MS), "tile TTL valid at 1200ms");
        check(!ticket.current(ttlId, 2201, Entry.TILE, false, CircleSourcePolicy.CIRCLE_TICKET_MAX_AGE_MS), "tile TTL expired at 1201ms");
        check(!ticket.current(ttlId, 1100, Entry.TILE, false, -1L), "negative maxAgeMs rejected");
        check(ticket.consume(ttlId, 1950, Entry.TILE, false, true, CircleSourcePolicy.CIRCLE_TICKET_MAX_AGE_MS), "tile consume succeeds at 950ms");
        check(!ticket.consume(ttlId, 1950, Entry.TILE, false, true, CircleSourcePolicy.CIRCLE_TICKET_MAX_AGE_MS), "tile double consume rejected");

        long ttlExpired = ticket.begin(3000, Entry.TILE, false);
        check(!ticket.consume(ttlExpired, 4201, Entry.TILE, false, true, CircleSourcePolicy.CIRCLE_TICKET_MAX_AGE_MS), "tile consume rejects 1201ms");
        check(!ticket.current(ttlExpired, 3100, Entry.TILE, false, CircleSourcePolicy.CIRCLE_TICKET_MAX_AGE_MS), "cleared after expired consume");

        System.out.println("CircleSourcePolicyTest: " + checks + " checks passed");
    }
}
