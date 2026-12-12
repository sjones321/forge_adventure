package forge.webtable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

import forge.LobbyPlayer;
import forge.deck.CardPool;
import forge.game.GameEntityView;
import forge.game.GameState;
import forge.game.card.CardView;
import forge.game.phase.PhaseType;
import forge.game.player.DelayedReveal;
import forge.game.player.IHasIcon;
import forge.game.player.PlayerView;
import forge.game.spellability.SpellAbilityView;
import forge.gamemodes.match.AbstractGuiGame;
import forge.gui.interfaces.IGuiGame;
import forge.item.PaperCard;
import forge.localinstance.skin.FSkinProp;
import forge.player.PlayerZoneUpdate;
import forge.trackable.TrackableCollection;
import forge.util.FSerializableFunction;
import forge.util.ITriggerEvent;
import forge.webtable.prompt.PendingPrompt;
import forge.webtable.prompt.PromptBridge;
import forge.webtable.prompt.PromptKind;
import forge.webtable.state.GameStateSerializer;

/**
 * Browser-backed {@link IGuiGame}. Blocking prompts go through {@link PromptBridge};
 * zone/stack/button updates publish JSON snapshots to connected seat clients.
 */
public final class WebTableGuiGame extends AbstractGuiGame {
    private final WebTableGuiBase guiBase;
    private final PromptBridge prompts = new PromptBridge();
    private final List<Consumer<Map<String, Object>>> stateListeners = new CopyOnWriteArrayList<>();
    private final List<String> actionLog = new CopyOnWriteArrayList<>();

    private volatile String promptMessage = "";
    private volatile String button1 = "OK";
    private volatile String button2 = "Cancel";
    private volatile boolean button1Enabled;
    private volatile boolean button2Enabled;
    private volatile Set<Integer> selectableIds = Set.of();
    private volatile Set<Integer> highlightedIds = Set.of();
    private volatile Set<Integer> weaklySelectableIds = Set.of();
    private volatile String seatToken;
    private volatile PlayerView humanPlayer;
    private volatile boolean matchStarted;

    public void setMatchStarted(final boolean matchStarted) {
        this.matchStarted = matchStarted;
    }

    public WebTableGuiGame(final WebTableGuiBase guiBase) {
        this.guiBase = guiBase;
    }

    public PromptBridge getPromptBridge() {
        return prompts;
    }

    public void setSeatToken(final String seatToken) {
        this.seatToken = seatToken;
    }

    public String getSeatToken() {
        return seatToken;
    }

    public void setHumanPlayer(final PlayerView humanPlayer) {
        this.humanPlayer = humanPlayer;
    }

    public PlayerView getHumanPlayer() {
        return humanPlayer;
    }

    public void addStateListener(final Consumer<Map<String, Object>> listener) {
        stateListeners.add(listener);
    }

    public void removeStateListener(final Consumer<Map<String, Object>> listener) {
        stateListeners.remove(listener);
    }

    public void setAutoRespond(final boolean auto) {
        prompts.setAutoRespond(auto);
    }

    public List<String> getActionLog() {
        return Collections.unmodifiableList(actionLog);
    }

    public void publishState() {
        final Map<String, Object> state = buildStateMap();
        for (final Consumer<Map<String, Object>> l : stateListeners) {
            try {
                l.accept(state);
            } catch (final Exception e) {
                System.err.println("[WebTable] state listener error: " + e.getMessage());
            }
        }
    }

    public Map<String, Object> buildStateMap() {
        final Map<String, Object> state = GameStateSerializer.serialize(
                getGameView(), humanPlayer, weaklySelectableIds, selectableIds, highlightedIds);
        state.put("type", "state");
        state.put("seatToken", seatToken);
        state.put("promptMessage", promptMessage);
        state.put("button1", button1);
        state.put("button2", button2);
        state.put("button1Enabled", button1Enabled);
        state.put("button2Enabled", button2Enabled);
        state.put("combatAttackers", isCombatDeclareAttackersInput());
        state.put("combatBlockers", isCombatDeclareBlockersInput());
        final PendingPrompt pending = prompts.getPending();
        state.put("pendingPrompt", pending == null ? null : pending.toClientMap());
        state.put("matchStarted", matchStarted);
        if (!Boolean.TRUE.equals(state.get("ready"))) {
            state.put("status", pending != null ? "Waiting for your answer…"
                    : "Setting up the match (loading decks, shuffling)…");
        }
        state.put("actionLog", new ArrayList<>(actionLog.subList(Math.max(0, actionLog.size() - 80), actionLog.size())));
        return state;
    }

    private void log(final String line) {
        actionLog.add(line);
        if (actionLog.size() > 400) {
            actionLog.subList(0, actionLog.size() - 300).clear();
        }
    }

    @Override
    protected void updateCurrentPlayer(final PlayerView player) {
        publishState();
    }

    @Override
    public void openView(final TrackableCollection<PlayerView> myPlayers) {
        if (myPlayers != null && !myPlayers.isEmpty()) {
            humanPlayer = myPlayers.get(0);
            setCurrentPlayer(humanPlayer);
        }
        publishState();
    }

    @Override
    public void showCombat() {
        publishState();
    }

    @Override
    public void finishGame() {
        log("Game finished");
        publishState();
    }

    @Override
    public void showPromptMessage(final PlayerView playerView, final String message, final CardView card) {
        promptMessage = message == null ? "" : message;
        if (message != null && !message.isBlank()) {
            log(message);
        }
        publishState();
    }

    @Override
    public void updateButtons(final PlayerView owner, final String label1, final String label2,
                              final boolean enable1, final boolean enable2, final boolean focus1) {
        button1 = label1 == null ? "OK" : label1;
        button2 = label2 == null ? "Cancel" : label2;
        button1Enabled = enable1;
        button2Enabled = enable2;
        publishState();
    }

    @Override
    public void flashIncorrectAction() {
    }

    @Override
    public void alertUser() {
    }

    @Override
    public void updatePhase(final boolean saveState) {
        publishState();
    }

    @Override
    public void updateTurn(final PlayerView player) {
        publishState();
    }

    @Override
    public void updateStack() {
        publishState();
    }

    @Override
    public void updateZones(final Iterable<PlayerZoneUpdate> zonesToUpdate) {
        publishState();
    }

    @Override
    public void updateCards(final Iterable<CardView> cards) {
        publishState();
    }

    @Override
    public void updateLives(final Iterable<PlayerView> livesUpdate) {
        publishState();
    }

    @Override
    public void updateManaPool(final Iterable<PlayerView> manaPoolUpdate) {
        publishState();
    }

    @Override
    public GameState getGamestate() {
        return null;
    }

    @Override
    public void setPanelSelection(final CardView hostCard) {
    }

    @Override
    public SpellAbilityView getAbilityToPlay(final CardView hostCard, final List<SpellAbilityView> abilities,
                                             final ITriggerEvent triggerEvent) {
        if (abilities == null || abilities.isEmpty()) {
            return null;
        }
        if (abilities.size() == 1) {
            return abilities.get(0);
        }
        return prompts.askOneIndex(PromptKind.ABILITY, "Choose ability",
                hostCard == null ? "Choose an ability" : hostCard.toString(),
                abilities, false, o -> String.valueOf(o));
    }

    @Override
    public Map<CardView, Integer> assignCombatDamage(final CardView attacker, final List<CardView> blockers,
                                                     final int damage, final GameEntityView defender,
                                                     final boolean overrideOrder, final boolean maySkip) {
        final Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("damage", damage);
        payload.put("maySkip", maySkip);
        payload.put("choices", PendingPrompt.choicesAsMaps(blockers, o -> String.valueOf(o)));
        final List<Integer> indices = prompts.ask(PromptKind.DAMAGE_ASSIGN, "Assign combat damage",
                "Assign " + damage + " damage", payload, p -> blockers == null || blockers.isEmpty()
                        ? List.of() : List.of(0));
        final Map<CardView, Integer> result = new HashMap<>();
        if (blockers != null && !blockers.isEmpty()) {
            final CardView target = PromptBridge.pickByIndices(blockers, indices).stream().findFirst()
                    .orElse(blockers.get(0));
            result.put(target, damage);
        }
        return result;
    }

    @Override
    public Map<Object, Integer> assignGenericAmount(final CardView effectSource, final Map<Object, Integer> target,
                                                    final int amount, final boolean atLeastOne, final String amountLabel) {
        return target;
    }

    @Override
    public void message(final String message, final String title) {
        log((title == null ? "" : title + ": ") + message);
        prompts.ask(PromptKind.MESSAGE, title, message, Map.of(), p -> Boolean.TRUE);
        publishState();
    }

    @Override
    public void showErrorDialog(final String message, final String title) {
        System.err.println("[WebTable] " + title + ": " + message);
        log("ERROR " + title + ": " + message);
        publishState();
    }

    @Override
    public boolean showConfirmDialog(final String message, final String title, final String yesButtonText,
                                     final String noButtonText, final boolean defaultYes) {
        final Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("defaultYes", defaultYes);
        payload.put("yesLabel", yesButtonText);
        payload.put("noLabel", noButtonText);
        return prompts.ask(PromptKind.CONFIRM, title, message, payload, p -> defaultYes);
    }

    @Override
    public int showOptionDialog(final String message, final String title, final FSkinProp icon,
                                final List<String> options, final int defaultOption) {
        return prompts.askOption(message, title, options, defaultOption);
    }

    @Override
    public String showInputDialog(final String message, final String title, final FSkinProp icon,
                                  final String initialInput, final List<String> inputOptions, final boolean isNumeric) {
        return prompts.askInput(message, title, initialInput, inputOptions, isNumeric);
    }

    @Override
    public boolean confirm(final CardView c, final String question, final boolean defaultIsYes,
                           final List<String> options) {
        return showConfirmDialog(question, c == null ? "Confirm" : c.toString(),
                options != null && !options.isEmpty() ? options.get(0) : "Yes",
                options != null && options.size() > 1 ? options.get(1) : "No",
                defaultIsYes);
    }

    @Override
    public <T> List<T> getChoices(final String message, final int min, final int max, final List<T> choices,
                                  final List<T> selected, final FSerializableFunction<T, String> display) {
        if (max <= 0) {
            // Info-only "choice" (min/max 0 or -1, e.g. reveal / revealAISkipCards): nothing to pick,
            // so never block the game thread (this stalled Match.startGame before the first state).
            announce(message, choices, o -> display == null ? String.valueOf(o) : display.apply((T) o));
            return new ArrayList<>();
        }
        return prompts.askChoices(message, min, max, choices,
                o -> display == null ? String.valueOf(o) : display.apply((T) o));
    }

    @Override
    public <T> void reveal(final String message, final List<T> items) {
        announce(message, items, String::valueOf);
    }

    /** Non-blocking: write an informational reveal into the action log / prompt banner and publish. */
    @SuppressWarnings("unchecked")
    private <T> void announce(final String message, final List<T> items,
                              final java.util.function.Function<T, String> labeler) {
        final StringBuilder sb = new StringBuilder(message == null ? "" : message);
        if (items != null && !items.isEmpty()) {
            final int limit = Math.min(items.size(), 40);
            for (int i = 0; i < limit; i++) {
                String label;
                try {
                    label = labeler.apply(items.get(i));
                } catch (final Exception e) {
                    label = String.valueOf(items.get(i));
                }
                sb.append("\n  - ").append(label);
            }
            if (items.size() > limit) {
                sb.append("\n  … and ").append(items.size() - limit).append(" more");
            }
        }
        if (sb.length() > 0) {
            log(sb.toString());
        }
        publishState();
    }

    @Override
    public <T> IGuiGame.OrderResult<T> order(final String title, final String top, final int remainingObjectsMin,
                                             final int remainingObjectsMax, final List<T> sourceChoices,
                                             final List<T> destChoices, final CardView referenceCard,
                                             final boolean sideboardingMode, final boolean showRememberCheckbox) {
        final List<T> ordered = sourceChoices == null ? List.of() : new ArrayList<>(sourceChoices);
        return new IGuiGame.OrderResult<>(ordered, false);
    }

    @Override
    public List<PaperCard> sideboard(final CardPool sideboard, final CardPool main, final String message) {
        return Collections.emptyList();
    }

    @Override
    public GameEntityView chooseSingleEntityForEffect(final String title, final List<? extends GameEntityView> optionList,
                                                      final DelayedReveal delayedReveal, final boolean isOptional) {
        final List<GameEntityView> options = optionList == null ? List.of() : new ArrayList<>(optionList);
        return prompts.askOneIndex(PromptKind.ENTITY, title, title, options, isOptional, o -> String.valueOf(o));
    }

    @Override
    public List<GameEntityView> chooseEntitiesForEffect(final String title, final List<? extends GameEntityView> optionList,
                                                        final int min, final int max, final DelayedReveal delayedReveal) {
        final List<GameEntityView> options = optionList == null ? List.of() : new ArrayList<>(optionList);
        return prompts.askChoices(title, min, max, options, o -> String.valueOf(o));
    }

    @Override
    public List<CardView> manipulateCardList(final String title, final Iterable<CardView> cards,
                                             final Iterable<CardView> manipulable, final boolean toTop,
                                             final boolean toBottom, final boolean toAnywhere) {
        final List<CardView> result = new ArrayList<>();
        if (cards != null) {
            for (final CardView c : cards) {
                result.add(c);
            }
        }
        return result;
    }

    @Override
    public void setCard(final CardView card) {
    }

    @Override
    public void setPlayerAvatar(final LobbyPlayer player, final IHasIcon ihi) {
    }

    @Override
    public void setHighlighted(final Iterable<GameEntityView> entities, final boolean b) {
        final Set<Integer> next = new HashSet<>(highlightedIds);
        if (entities != null) {
            for (final GameEntityView e : entities) {
                if (e == null) {
                    continue;
                }
                if (b) {
                    next.add(e.getId());
                } else {
                    next.remove(e.getId());
                }
            }
        }
        highlightedIds = Set.copyOf(next);
        publishState();
    }

    @Override
    public void setSelectables(final Iterable<CardView> cards, final int min, final int max) {
        final Set<Integer> ids = new HashSet<>();
        if (cards != null) {
            for (final CardView c : cards) {
                if (c != null) {
                    ids.add(c.getId());
                }
            }
        }
        selectableIds = Set.copyOf(ids);
        publishState();
    }

    @Override
    public void clearSelectables() {
        selectableIds = Set.of();
        publishState();
    }

    @Override
    public boolean isSelecting() {
        return !selectableIds.isEmpty();
    }

    @Override
    public void setWeaklySelectable(final Iterable<CardView> cards) {
        final Set<Integer> ids = new HashSet<>();
        if (cards != null) {
            for (final CardView c : cards) {
                if (c != null) {
                    ids.add(c.getId());
                }
            }
        }
        weaklySelectableIds = Set.copyOf(ids);
        publishState();
    }

    @Override
    public void clearWeaklySelectable() {
        weaklySelectableIds = Set.of();
        publishState();
    }

    @Override
    public boolean isUiSetToSkipPhase(final PlayerView playerTurn, final PhaseType phase) {
        return false;
    }

    public WebTableGuiBase getGuiBase() {
        return guiBase;
    }
}
