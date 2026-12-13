package forge.app;

/**
 * When the phase strip is red (auto-skip), empty-stack priority on that step
 * should pass without a click. Main phases and declare attackers/blockers stay
 * interactive. A stack item or a real prompt still stops.
 */
final class BattlefieldPhaseSkip {
    private BattlefieldPhaseSkip() {
    }

    /**
     * @param skippablePhase false for Main 1/2 and declare attackers/blockers
     * @param stripYields    true when that row's chip is red (do not stop)
     * @param stackEmpty     no spell or ability waiting
     * @param promptAsks     targeting, mana, yes/no, or another real question
     */
    static boolean shouldAutoPass(boolean skippablePhase, boolean stripYields, boolean stackEmpty,
            boolean promptAsks) {
        return skippablePhase && stripYields && stackEmpty && !promptAsks;
    }

    static boolean skippableEmptyPhase(String phaseName) {
        if (phaseName == null || phaseName.isBlank()) return false;
        return switch (phaseName) {
            case "MAIN1", "MAIN2", "COMBAT_DECLARE_ATTACKERS", "COMBAT_DECLARE_BLOCKERS" -> false;
            case "UPKEEP", "DRAW", "COMBAT_BEGIN", "COMBAT_FIRST_STRIKE_DAMAGE", "COMBAT_DAMAGE",
                    "COMBAT_END", "END_OF_TURN", "CLEANUP" -> true;
            default -> false;
        };
    }
}
