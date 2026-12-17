package dev.craftai.bridge;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import dev.craftai.protocol.ErrorCode;
import dev.craftai.protocol.Json;
import dev.craftai.protocol.RpcException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

/**
 * GUI semântica (ADR-008, EP-15): abre o menu de um bloco para um FakePlayer e opera os slots pelo mesmo caminho que
 * o pacote de clique do cliente ({@link AbstractContainerMenu#clicked}). Nada de pixels: o agente lê o estado do menu
 * (slots, item no cursor, data slots) e age por índice de slot.
 *
 * <p>Cada {@link Session} tem o próprio FakePlayer (perfil próprio), separado do jogador de
 * {@code player_use}/{@code player_break} — que limpa o inventário a cada ação — e dos outros cenários que o GameTest
 * roda em paralelo. A sessão das ferramentas MCP é {@link #mcp()}; cada execução de cenário cria a sua.
 */
final class MenuOps {

    private static final Field DATA_SLOTS = dataSlotsField();
    private static final Session MCP = new Session("[CraftAI-GUI]");
    /** Jogador real do cliente (singleplayer): a tela abre de verdade e o menu do cliente pode ser comparado (EP-17). */
    private static final Session REAL = new Session(null);
    /** Sessão usada pelas ferramentas MCP depois do último gui_open. */
    private static Session current = MCP;
    private static int nextContainerId = 100;

    private MenuOps() {}

    static Session mcp() {
        return current;
    }

    /** Sessão de GUI de um jogador (simulado, ou o real do cliente). Só é usada na thread do servidor. */
    static final class Session {
        private final GameProfile profile; // null = jogador real
        private ServerPlayer player;
        private BlockPos openPos;

        Session(String name) {
            if (name == null) {
                this.profile = null;
                return;
            }
            String n = name.length() > 16 ? name.substring(0, 16) : name;
            this.profile = new GameProfile(UUID.nameUUIDFromBytes(("craftai-gui:" + name).getBytes(StandardCharsets.UTF_8)), n);
        }

        boolean real() {
            return profile == null;
        }

        ServerPlayer player(ServerLevel level) {
            if (real()) {
                player = level.getServer().getPlayerList().getPlayers().stream()
                        .filter(p -> !(p instanceof FakePlayer)).findFirst()
                        .orElseThrow(() -> err("Não há jogador real conectado.",
                                "Use instance_start {type: client} + world_open, ou gui_open sem 'as: player' (jogador simulado)."));
                return player;
            }
            if (player == null || player.level() != level || player.isRemoved()) player = FakePlayerFactory.get(level, profile);
            return player;
        }

        boolean isOpen() {
            return player != null && openPos != null && player.containerMenu != player.inventoryMenu;
        }

        // -------------------------------------------------------------- open / close

        /** Abre o menu do bloco em {@code pos} com o inventário dado (null = vazio). */
        JsonObject open(ServerLevel level, BlockPos pos, JsonArray inventory) {
            ServerOps.requireLoaded(level, pos);
            ServerPlayer fp = player(level);
            closeQuietly();
            // O jogador simulado sempre começa vazio; o real só tem o inventário trocado se 'inventory' for informado.
            if (!real() || inventory != null) fp.getInventory().clearContent();
            fp.inventoryMenu.setCarried(ItemStack.EMPTY);
            if (inventory != null) {
                for (int i = 0; i < inventory.size(); i++) {
                    JsonObject s = inventory.get(i).getAsJsonObject();
                    int slot = s.has("slot") ? s.get("slot").getAsInt() : i;
                    if (slot < 0 || slot >= 36) throw err("Slot de inventário " + slot + " fora de 0..35.", "Ajuste 'inventory'.");
                    fp.getInventory().setItem(slot, new ItemStack(ServerOps.item(Json.requireStr(s, "item")),
                            Math.max(1, Json.integer(s, "count", 1))));
                }
            }
            if (real()) {
                fp.getAbilities().flying = true; // em cima do bloco, olhando para baixo, sem cair
                fp.onUpdateAbilities();
                fp.teleportTo(level, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, java.util.Set.of(), fp.getYRot(), 90, true);
                fp.inventoryMenu.broadcastChanges();
            } else {
                Vec3 eye = Vec3.atCenterOf(pos).add(0, 1.5 - fp.getEyeHeight(), 0);
                fp.snapTo(eye.x, eye.y, eye.z, 0, 90);
            }
            fp.setShiftKeyDown(false);

            // 1) Caminho real do mod: clique direito com a mão vazia (exercita useWithoutItem / getMenuProvider).
            int selected = fp.getInventory().getSelectedSlot();
            ItemStack held = fp.getInventory().getItem(selected);
            fp.getInventory().setItem(selected, ItemStack.EMPTY);
            Direction face = Direction.UP;
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos).relative(face, 0.5), face, pos, false);
            String useResult = ServerOps.resultName(fp.gameMode.useItemOn(fp, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, hit));
            fp.getInventory().setItem(selected, held);

            String via = "player_open";
            if (fp.containerMenu == fp.inventoryMenu) {
                // 2) FakePlayer.openMenu do NeoForge não cria menus: cria-se pelo MenuProvider que o próprio mod expõe
                //    (o jogador real usa openMenu, que também abre a tela no cliente).
                MenuProvider provider = level.getBlockState(pos).getMenuProvider(level, pos);
                if (provider == null && level.getBlockEntity(pos) instanceof MenuProvider mp) provider = mp;
                if (provider == null) {
                    throw err("O bloco em " + pos.toShortString() + " ("
                                    + BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock())
                                    + ") não abriu menu (clique direito resultou em " + useResult + ") e não expõe MenuProvider.",
                            "Confira se o bloco tem GUI; use inspect para ver o block entity.");
                }
                if (real()) {
                    fp.openMenu(provider);
                    if (fp.containerMenu == fp.inventoryMenu) {
                        throw err("O MenuProvider de " + pos.toShortString() + " não abriu menu.", "Verifique createMenu no código do mod.");
                    }
                } else {
                    nextContainerId = nextContainerId % 1000 + 1;
                    AbstractContainerMenu menu = provider.createMenu(nextContainerId, fp.getInventory(), fp);
                    if (menu == null) {
                        throw err("O MenuProvider de " + pos.toShortString() + " devolveu menu nulo.", "Verifique createMenu no código do mod.");
                    }
                    fp.containerMenu = menu;
                }
                via = "menu_provider";
            }
            openPos = pos;
            fp.containerMenu.broadcastChanges();
            JsonObject out = state(false);
            out.addProperty("useResult", useResult);
            out.addProperty("openedVia", via);
            return out;
        }

        JsonObject close() {
            boolean wasOpen = isOpen();
            closeQuietly();
            JsonObject out = Json.obj("closed", wasOpen);
            if (player != null) out.add("inventory", inventory(player));
            return out;
        }

        void closeQuietly() {
            if (player != null && player.containerMenu != player.inventoryMenu) {
                if (real()) {
                    player.closeContainer(); // fecha também a tela do cliente
                } else {
                    player.containerMenu.removed(player); // devolve o item do cursor ao inventário/chão, como no jogo
                    player.containerMenu = player.inventoryMenu;
                }
            }
            openPos = null;
        }

        // -------------------------------------------------------------- click / button / state

        JsonObject click(int slot, String modeName, int button) {
            AbstractContainerMenu menu = requireOpen().containerMenu;
            String mode = modeName.toUpperCase(Locale.ROOT);
            ContainerInput input;
            try {
                input = ContainerInput.valueOf(mode);
            } catch (IllegalArgumentException e) {
                throw err("Modo de clique inválido: " + modeName + ".", "Use pickup, quick_move, swap, clone, throw, quick_craft ou pickup_all.");
            }
            if (slot != -999 && (slot < 0 || slot >= menu.slots.size())) {
                throw err("Slot " + slot + " fora do menu (0.." + (menu.slots.size() - 1) + ").",
                        "Use gui_state para ver os índices; -999 = clique fora da janela.");
            }
            JsonObject before = slot >= 0 ? stack(menu.getSlot(slot).getItem()) : null;
            menu.clicked(slot, button, input, player);
            menu.broadcastChanges();
            JsonObject out = Json.obj("slot", slot, "mode", mode.toLowerCase(Locale.ROOT), "button", button);
            if (before != null) {
                out.add("slotBefore", before);
                out.add("slotAfter", stack(menu.getSlot(slot).getItem()));
            }
            out.add("carried", stack(menu.getCarried()));
            return out;
        }

        JsonObject button(int id) {
            ServerPlayer fp = requireOpen();
            boolean accepted = fp.containerMenu.clickMenuButton(fp, id);
            fp.containerMenu.broadcastChanges();
            return Json.obj("id", id, "accepted", accepted);
        }

        ServerPlayer requireOpen() {
            if (!isOpen()) throw err("Nenhum menu aberto.", "Abra um com gui_open {pos}.");
            if (!player.containerMenu.stillValid(player)) {
                BlockPos was = openPos;
                closeQuietly();
                throw err("O menu de " + was.toShortString() + " deixou de ser válido (bloco removido ou trocado) e foi fechado.",
                        "Confira o bloco e reabra com gui_open.");
            }
            return player;
        }

        JsonObject state(boolean includeEmpty) {
            AbstractContainerMenu menu = requireOpen().containerMenu;
            JsonObject out = new JsonObject();
            out.add("pos", Json.pos(openPos.getX(), openPos.getY(), openPos.getZ()));
            out.addProperty("menu", menuType(menu));
            out.addProperty("player", real() ? "real" : "simulated");
            Inventory inv = player.getInventory();
            JsonArray slots = new JsonArray();
            int blockSlots = 0;
            for (Slot s : menu.slots) {
                boolean own = s.container == inv;
                if (!own) blockSlots++;
                ItemStack st = s.getItem();
                if (st.isEmpty() && own && !includeEmpty) continue;
                JsonObject o = Json.obj("slot", s.index, "role", own ? "player" : "block");
                if (own) o.addProperty("inventorySlot", s.getContainerSlot());
                JsonObject item = stack(st);
                o.add("item", item.get("item"));
                o.add("count", item.get("count"));
                slots.add(o);
            }
            out.addProperty("slotCount", menu.slots.size());
            out.addProperty("blockSlots", blockSlots);
            out.add("slots", slots);
            out.add("carried", stack(menu.getCarried()));
            JsonArray data = new JsonArray();
            for (DataSlot d : dataSlots(menu)) data.add(d.get());
            out.add("data", data);
            return out;
        }

        AbstractContainerMenu menu() {
            return requireOpen().containerMenu;
        }
    }

    // ------------------------------------------------------------------ RPCs das ferramentas MCP (sessão global)

    static JsonElement open(ServerLevel level, JsonObject p) {
        BlockPos pos = ServerOps.blockPos(Json.requirePos(p, "pos"));
        String as = Json.str(p, "as", "simulated");
        Session next = switch (as) {
            case "simulated" -> MCP;
            case "player" -> REAL;
            default -> throw err("'as' inválido: " + as + ".", "Use simulated (padrão) ou player (jogador real do cliente).");
        };
        if (next != current) current.closeQuietly();
        current = next;
        return current.open(level, pos, p.has("inventory") ? p.getAsJsonArray("inventory") : null);
    }

    static JsonElement state(ServerLevel level, JsonObject p) {
        current.player(level);
        return current.state(Json.bool(p, "includeEmpty", false));
    }

    static JsonElement click(ServerLevel level, JsonObject p) {
        current.player(level);
        JsonObject out = current.click(Json.integer(p, "slot", -999), Json.str(p, "mode", "pickup"), Json.integer(p, "button", 0));
        out.add("state", current.state(false));
        return out;
    }

    static JsonElement button(ServerLevel level, JsonObject p) {
        current.player(level);
        JsonObject out = current.button(Json.integer(p, "id", 0));
        out.add("state", current.state(false));
        return out;
    }

    static JsonElement close(ServerLevel level) {
        current.player(level);
        return current.close();
    }

    // ------------------------------------------------------------------ utilidades

    static RpcException err(String message, String nextStep) {
        return new RpcException(ErrorCode.INVALID_ARGUMENT, message + " Próximo passo: " + nextStep);
    }

    private static JsonArray inventory(ServerPlayer fp) {
        JsonArray arr = new JsonArray();
        Inventory inv = fp.getInventory();
        for (int i = 0; i < 36; i++) {
            ItemStack st = inv.getItem(i);
            if (!st.isEmpty()) arr.add(Json.obj("slot", i, "item", ServerOps.itemId(st.getItem()), "count", st.getCount()));
        }
        return arr;
    }

    static JsonObject stack(ItemStack st) {
        return st.isEmpty() ? Json.obj("item", "minecraft:air", "count", 0)
                : Json.obj("item", ServerOps.itemId(st.getItem()), "count", st.getCount());
    }

    static String menuType(AbstractContainerMenu menu) {
        try {
            Identifier id = BuiltInRegistries.MENU.getKey(menu.getType());
            return id == null ? menu.getClass().getName() : id.toString();
        } catch (UnsupportedOperationException e) { // o inventário do jogador não tem MenuType
            return "minecraft:inventory";
        }
    }

    @SuppressWarnings("unchecked")
    static List<DataSlot> dataSlots(AbstractContainerMenu menu) {
        if (DATA_SLOTS == null) return List.of();
        try {
            return (List<DataSlot>) DATA_SLOTS.get(menu);
        } catch (IllegalAccessException e) {
            return List.of();
        }
    }

    private static Field dataSlotsField() {
        try {
            Field f = AbstractContainerMenu.class.getDeclaredField("dataSlots");
            f.setAccessible(true);
            return f;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }
}
