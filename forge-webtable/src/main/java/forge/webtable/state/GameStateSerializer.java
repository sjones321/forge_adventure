package forge.webtable.state;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import forge.game.GameView;
import forge.game.card.CardView;
import forge.game.player.PlayerView;
import forge.game.spellability.StackItemView;
import forge.game.zone.ZoneType;
import forge.util.collect.FCollectionView;

/**
 * Seat-aware JSON snapshot of a {@link GameView}. Hidden zones belonging to
 * opponents (hand, library) are never fully revealed — only counts.
 */
public final class GameStateSerializer {
    private GameStateSerializer() {
    }

    public static Map<String, Object> serialize(final GameView game, final PlayerView viewer,
                                                final Set<Integer> playableIds,
                                                final Set<Integer> selectableIds,
                                                final Set<Integer> highlightedIds) {
        final Map<String, Object> root = new LinkedHashMap<>();
        if (game == null) {
            root.put("ready", false);
            return root;
        }
        root.put("ready", true);
        root.put("gameOver", game.isGameOver());
        root.put("turn", game.getTurn());
        root.put("phase", game.getPhase() == null ? null : game.getPhase().name());
        final PlayerView turnPlayer = game.getPlayerTurn();
        root.put("turnPlayerId", turnPlayer == null ? null : turnPlayer.getId());
        root.put("priorityPlayerId", findPriorityPlayerId(game));
        root.put("viewerId", viewer == null ? null : viewer.getId());
        root.put("players", serializePlayers(game, viewer, playableIds, selectableIds, highlightedIds));
        root.put("stack", serializeStack(game.getStack()));
        root.put("playableIds", playableIds == null ? List.of() : new ArrayList<>(playableIds));
        root.put("selectableIds", selectableIds == null ? List.of() : new ArrayList<>(selectableIds));
        root.put("highlightedIds", highlightedIds == null ? List.of() : new ArrayList<>(highlightedIds));
        return root;
    }

    private static Integer findPriorityPlayerId(final GameView game) {
        if (game.getPlayers() == null) {
            return null;
        }
        for (final PlayerView p : game.getPlayers()) {
            if (p != null && p.getHasPriority()) {
                return p.getId();
            }
        }
        return null;
    }

    private static List<Map<String, Object>> serializePlayers(final GameView game, final PlayerView viewer,
                                                              final Set<Integer> playableIds,
                                                              final Set<Integer> selectableIds,
                                                              final Set<Integer> highlightedIds) {
        final List<Map<String, Object>> out = new ArrayList<>();
        if (game.getPlayers() == null) {
            return out;
        }
        for (final PlayerView p : game.getPlayers()) {
            if (p == null) {
                continue;
            }
            final boolean isViewer = viewer != null && p.getId() == viewer.getId();
            final Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", p.getId());
            m.put("name", p.getName());
            m.put("life", p.getLife());
            m.put("isViewer", isViewer);
            m.put("isAi", p.isAI());
            m.put("hasPriority", p.getHasPriority());
            m.put("commanderInfo", p.getPlayerCommanderInfo());
            m.put("commanderDamage", serializeCommanderDamage(p, game));
            m.put("mana", serializeMana(p));
            m.put("handCount", zoneCount(p, ZoneType.Hand));
            m.put("libraryCount", zoneCount(p, ZoneType.Library));
            m.put("graveyardCount", zoneCount(p, ZoneType.Graveyard));
            m.put("exileCount", zoneCount(p, ZoneType.Exile));
            m.put("hand", isViewer ? serializeCards(p.getCards(ZoneType.Hand), playableIds, selectableIds, highlightedIds)
                    : List.of());
            m.put("battlefield", serializeBattlefield(p, playableIds, selectableIds, highlightedIds));
            m.put("command", serializeCards(p.getCards(ZoneType.Command), playableIds, selectableIds, highlightedIds));
            // Graveyard and exile are public information
            m.put("graveyard", serializeCards(p.getCards(ZoneType.Graveyard), playableIds, selectableIds, highlightedIds));
            m.put("exile", serializeCards(p.getCards(ZoneType.Exile), playableIds, selectableIds, highlightedIds));
            out.add(m);
        }
        return out;
    }

    private static Map<String, Integer> serializeCommanderDamage(final PlayerView p, final GameView game) {
        final Map<String, Integer> out = new LinkedHashMap<>();
        if (game.getPlayers() == null) {
            return out;
        }
        for (final PlayerView other : game.getPlayers()) {
            if (other == null || other.getId() == p.getId()) {
                continue;
            }
            final List<CardView> commanders = other.getCommanders();
            if (commanders == null) {
                continue;
            }
            for (final CardView cmd : commanders) {
                if (cmd == null) {
                    continue;
                }
                final int dmg = p.getCommanderDamage(cmd);
                if (dmg > 0) {
                    out.put(cmd.toString(), dmg);
                }
            }
        }
        return out;
    }

    private static String serializeMana(final PlayerView p) {
        // ManaAtom bytes: W=1, U=2, B=4, R=8, G=16, C=32 (approx Forge encoding)
        final StringBuilder sb = new StringBuilder();
        final char[] labels = {'W', 'U', 'B', 'R', 'G', 'C'};
        final byte[] colors = {1, 2, 4, 8, 16, 32};
        for (int i = 0; i < colors.length; i++) {
            final int amt = p.getMana(colors[i]);
            if (amt > 0) {
                if (sb.length() > 0) {
                    sb.append(' ');
                }
                sb.append(amt).append(labels[i]);
            }
        }
        return sb.toString();
    }

    private static int zoneCount(final PlayerView p, final ZoneType zone) {
        final FCollectionView<CardView> cards = p.getCards(zone);
        return cards == null ? 0 : cards.size();
    }

    private static Map<String, Object> serializeBattlefield(final PlayerView p,
                                                            final Set<Integer> playableIds,
                                                            final Set<Integer> selectableIds,
                                                            final Set<Integer> highlightedIds) {
        final List<Map<String, Object>> lands = new ArrayList<>();
        final List<Map<String, Object>> nonlands = new ArrayList<>();
        final FCollectionView<CardView> cards = p.getCards(ZoneType.Battlefield);
        if (cards != null) {
            for (final CardView c : cards) {
                final Map<String, Object> cm = serializeCard(c, playableIds, selectableIds, highlightedIds);
                if (c.getCurrentState() != null && c.getCurrentState().isLand()) {
                    lands.add(cm);
                } else {
                    nonlands.add(cm);
                }
            }
        }
        final Map<String, Object> bf = new LinkedHashMap<>();
        bf.put("lands", lands);
        bf.put("permanents", nonlands);
        return bf;
    }

    private static List<Map<String, Object>> serializeCards(final FCollectionView<CardView> cards,
                                                            final Set<Integer> playableIds,
                                                            final Set<Integer> selectableIds,
                                                            final Set<Integer> highlightedIds) {
        final List<Map<String, Object>> out = new ArrayList<>();
        if (cards == null) {
            return out;
        }
        for (final CardView c : cards) {
            out.add(serializeCard(c, playableIds, selectableIds, highlightedIds));
        }
        return out;
    }

    public static Map<String, Object> serializeCard(final CardView c,
                                                    final Set<Integer> playableIds,
                                                    final Set<Integer> selectableIds,
                                                    final Set<Integer> highlightedIds) {
        final Map<String, Object> m = new LinkedHashMap<>();
        if (c == null) {
            return m;
        }
        m.put("id", c.getId());
        final CardView.CardStateView state = c.getCurrentState();
        final String name = state == null ? c.toString() : state.getName();
        m.put("name", name);
        m.put("imageKey", state == null ? null : state.getTrackableImageKey());
        m.put("setCode", state == null ? null : state.getSetCode());
        m.put("type", state == null ? "" : String.valueOf(state.getType()));
        m.put("power", state == null ? null : state.getPower());
        m.put("toughness", state == null ? null : state.getToughness());
        m.put("tapped", c.isTapped());
        m.put("sick", c.hasSickness());
        m.put("isLand", state != null && state.isLand());
        m.put("isCreature", state != null && state.isCreature());
        m.put("zone", c.getZone() == null ? null : c.getZone().name());
        m.put("playable", playableIds != null && playableIds.contains(c.getId()));
        m.put("selectable", selectableIds != null && selectableIds.contains(c.getId()));
        m.put("highlighted", highlightedIds != null && highlightedIds.contains(c.getId()));
        m.put("attacking", c.isAttacking());
        m.put("blocking", c.isBlocking());
        return m;
    }

    private static List<Map<String, Object>> serializeStack(final FCollectionView<StackItemView> stack) {
        final List<Map<String, Object>> out = new ArrayList<>();
        if (stack == null) {
            return out;
        }
        for (final StackItemView si : stack) {
            if (si == null) {
                continue;
            }
            final Map<String, Object> m = new LinkedHashMap<>();
            m.put("key", si.getKey());
            m.put("text", si.toString());
            final CardView source = si.getSourceCard();
            m.put("sourceId", source == null ? null : source.getId());
            m.put("sourceName", source == null ? null : source.toString());
            out.add(m);
        }
        return out;
    }
}
