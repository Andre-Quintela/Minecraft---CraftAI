package dev.craftai.bridge;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dev.craftai.protocol.ErrorCode;
import dev.craftai.protocol.Json;
import dev.craftai.protocol.RpcException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CollectionTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;

/**
 * Condições tipadas (vault: Asserções Tipadas). A mesma forma JSON serve para {@code wait_until}, checagens imediatas
 * e asserções de cenário. Exatamente uma família por condição:
 * <pre>
 * {"block":    {"pos":[x,y,z], "is":"mod:id", "properties":{"lit":"true"}}            (ou "air": true)
 * {"inventory":{"pos":..., "side":?, "slot":?, "item":?, "empty":?, &lt;número&gt;}}      conta itens
 * {"energy":   {"pos":..., "side":?, &lt;número&gt;}}                                     FE armazenada
 * {"fluid":    {"pos":..., "side":?, "tank":?, "fluid":?, "empty":?, &lt;número&gt;}}       mB (padrão: algum fluido)
 * {"entities": {"from":..,"to":.. | "pos":..,"radius":r, "type":?, "item":?, &lt;número&gt;}} (padrão: existe ≥ 1)
 * {"nbt":      {"pos":..., "path":"items.stacks[1].count", "equals":v | &lt;número&gt;}}
 * {"logs":     {"level":"ERROR|WARN", "regex":?, &lt;número&gt;}}                         (padrão: nenhum)
 * {"gui":      {"open":?, "type":?, "slot":? | "carried":true | "data":i, "item":?, "empty":?, &lt;número&gt;}}
 *             menu aberto por gui_open (slot/carried contam itens; data = valor do data slot i)
 * &lt;número&gt; = qualquer combinação de equals | min | max | less_than | greater_than
 * "not": true inverte o resultado.
 * </pre>
 * Posições são relativas a {@code origin} (arena de cenário) ou absolutas quando origin = (0,0,0).
 */
final class Conditions {
    static final List<String> FAMILIES = List.of("block", "inventory", "energy", "fluid", "entities", "nbt", "logs", "gui", "inspector");

    record Result(boolean passed, String kind, JsonElement expected, JsonElement actual, String message) {
        JsonObject toJson() {
            JsonObject o = Json.obj("passed", passed, "kind", kind);
            if (expected != null) o.add("expected", expected);
            if (actual != null) o.add("actual", actual);
            if (message != null) o.addProperty("message", message);
            return o;
        }
    }

    private Conditions() {}

    static Result evaluate(ServerLevel level, JsonObject cond, BlockPos origin, long logsAfterSeq) {
        return evaluate(level, cond, origin, logsAfterSeq, MenuOps.mcp());
    }

    static Result evaluate(ServerLevel level, JsonObject cond, BlockPos origin, long logsAfterSeq, MenuOps.Session gui) {
        String family = null;
        for (String f : FAMILIES) {
            if (cond.has(f)) {
                if (family != null) throw invalid("Condição com mais de uma família (" + family + ", " + f + ").");
                family = f;
            }
        }
        if (family == null) throw invalid("Condição sem família. Use uma de: " + FAMILIES);
        if (!cond.get(family).isJsonObject()) throw invalid("'" + family + "' deve ser um objeto.");
        JsonObject c = cond.getAsJsonObject(family);
        Result r = switch (family) {
            case "block" -> block(level, c, origin);
            case "inventory" -> inventory(level, c, origin);
            case "energy" -> energy(level, c, origin);
            case "fluid" -> fluid(level, c, origin);
            case "entities" -> entities(level, c, origin);
            case "nbt" -> nbt(level, c, origin);
            case "logs" -> logs(c, logsAfterSeq);
            case "gui" -> gui(c, gui);
            case "inspector" -> inspector(level, c, origin);
            default -> throw invalid("Família desconhecida: " + family);
        };
        if (Json.bool(cond, "not", false)) {
            return new Result(!r.passed, "not " + r.kind, r.expected, r.actual, r.message);
        }
        return r;
    }

    // ------------------------------------------------------------------ famílias

    private static Result block(ServerLevel level, JsonObject c, BlockPos origin) {
        BlockPos pos = pos(c, "pos", origin);
        BlockState state = level.getBlockState(pos);
        String id = String.valueOf(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
        JsonObject actual = Json.obj("block", id);
        JsonObject props = new JsonObject();
        for (Property<?> p : state.getProperties()) props.addProperty(p.getName(), valueName(state, p));
        if (!props.isEmpty()) actual.add("properties", props);
        boolean passed = true;
        JsonObject expected = new JsonObject();
        if (Json.bool(c, "air", false)) {
            expected.addProperty("air", true);
            passed = state.isAir();
        }
        String is = Json.str(c, "is", null);
        if (is != null) {
            expected.addProperty("block", is);
            passed &= id.equals(is.contains(":") ? is : "minecraft:" + is);
        }
        if (c.has("properties") && c.get("properties").isJsonObject()) {
            JsonObject want = c.getAsJsonObject("properties");
            expected.add("properties", want);
            for (Map.Entry<String, JsonElement> e : want.entrySet()) {
                JsonElement got = props.get(e.getKey());
                passed &= got != null && got.getAsString().equalsIgnoreCase(e.getValue().getAsString());
            }
        }
        return new Result(passed, "block", expected, actual, null);
    }

    private static <T extends Comparable<T>> String valueName(BlockState state, Property<T> p) {
        return p.getName(state.getValue(p));
    }

    private static Result inventory(ServerLevel level, JsonObject c, BlockPos origin) {
        BlockPos pos = pos(c, "pos", origin);
        ResourceHandler<ItemResource> items = level.getCapability(Capabilities.Item.BLOCK, pos, side(c));
        if (items == null) {
            return new Result(false, "inventory", null, null, "O bloco em " + pos.toShortString() + " não expõe capability de itens.");
        }
        String item = Json.str(c, "item", null);
        String itemId = item == null ? null : item.contains(":") ? item : "minecraft:" + item;
        int slot = Json.integer(c, "slot", -1);
        if (slot >= items.size()) throw invalid("Slot " + slot + " inexistente (slots: " + items.size() + ").");
        long count = 0;
        JsonArray contents = new JsonArray();
        for (int i = 0; i < items.size(); i++) {
            ItemResource res = items.getResource(i);
            if (res.isEmpty()) continue;
            String id = String.valueOf(BuiltInRegistries.ITEM.getKey(res.getItem()));
            long amount = items.getAmountAsLong(i);
            if (slot < 0 || slot == i) contents.add(Json.obj("slot", i, "item", id, "count", amount));
            if ((slot < 0 || slot == i) && (itemId == null || itemId.equals(id))) count += amount;
        }
        JsonObject expected = new JsonObject();
        if (itemId != null) expected.addProperty("item", itemId);
        if (slot >= 0) expected.addProperty("slot", slot);
        boolean passed;
        if (Json.bool(c, "empty", false)) {
            expected.addProperty("empty", true);
            passed = count == 0;
        } else if (hasNumber(c)) {
            passed = matchNumber(c, count, expected);
        } else {
            expected.addProperty("min", 1);
            passed = count >= 1;
        }
        return new Result(passed, "inventory", expected, Json.obj("count", count, "contents", contents), null);
    }

    private static Result energy(ServerLevel level, JsonObject c, BlockPos origin) {
        BlockPos pos = pos(c, "pos", origin);
        EnergyHandler energy = level.getCapability(Capabilities.Energy.BLOCK, pos, side(c));
        if (energy == null) {
            return new Result(false, "energy", null, null, "O bloco em " + pos.toShortString() + " não expõe capability de energia.");
        }
        if (!hasNumber(c)) throw invalid("energy exige equals/min/max/less_than/greater_than.");
        JsonObject expected = new JsonObject();
        long amount = energy.getAmountAsLong();
        boolean passed = matchNumber(c, amount, expected);
        return new Result(passed, "energy", expected, Json.obj("amount", amount, "capacity", energy.getCapacityAsLong()), null);
    }

    private static Result fluid(ServerLevel level, JsonObject c, BlockPos origin) {
        BlockPos pos = pos(c, "pos", origin);
        ResourceHandler<FluidResource> fluids = level.getCapability(Capabilities.Fluid.BLOCK, pos, side(c));
        if (fluids == null) {
            return new Result(false, "fluid", null, null, "O bloco em " + pos.toShortString() + " não expõe capability de fluidos.");
        }
        String fluid = Json.str(c, "fluid", null);
        String fluidId = fluid == null ? null : fluid.contains(":") ? fluid : "minecraft:" + fluid;
        int tank = Json.integer(c, "tank", -1);
        if (tank >= fluids.size()) throw invalid("Tanque " + tank + " inexistente (tanques: " + fluids.size() + ").");
        long amount = 0;
        JsonArray contents = new JsonArray();
        for (int i = 0; i < fluids.size(); i++) {
            FluidResource res = fluids.getResource(i);
            if (res.isEmpty()) continue;
            String id = String.valueOf(BuiltInRegistries.FLUID.getKey(res.getFluid()));
            long mb = fluids.getAmountAsLong(i);
            if (tank < 0 || tank == i) contents.add(Json.obj("tank", i, "fluid", id, "amount", mb));
            if ((tank < 0 || tank == i) && (fluidId == null || fluidId.equals(id))) amount += mb;
        }
        JsonObject expected = new JsonObject();
        if (fluidId != null) expected.addProperty("fluid", fluidId);
        if (tank >= 0) expected.addProperty("tank", tank);
        boolean passed;
        if (Json.bool(c, "empty", false)) {
            expected.addProperty("empty", true);
            passed = amount == 0;
        } else if (hasNumber(c)) {
            passed = matchNumber(c, amount, expected);
        } else {
            expected.addProperty("min", 1);
            passed = amount >= 1;
        }
        return new Result(passed, "fluid", expected, Json.obj("amount", amount, "contents", contents), null);
    }

    private static Result entities(ServerLevel level, JsonObject c, BlockPos origin) {
        AABB box;
        if (Json.has(c, "from") && Json.has(c, "to")) {
            BlockPos a = pos(c, "from", origin);
            BlockPos b = pos(c, "to", origin);
            BlockPos min = BlockPos.min(a, b);
            BlockPos max = BlockPos.max(a, b);
            box = new AABB(min.getX(), min.getY(), min.getZ(), max.getX() + 1, max.getY() + 1, max.getZ() + 1);
        } else {
            BlockPos p = pos(c, "pos", origin);
            double r = Math.max(0.5, Json.has(c, "radius") ? c.get("radius").getAsDouble() : 2.0);
            box = new AABB(p).inflate(r);
        }
        String type = Json.str(c, "type", null);
        String typeId = type == null ? null : type.contains(":") ? type : "minecraft:" + type;
        String item = Json.str(c, "item", null);
        String itemId = item == null ? null : item.contains(":") ? item : "minecraft:" + item;
        long count = 0;
        JsonArray found = new JsonArray();
        for (Entity e : level.getEntities((Entity) null, box, e -> true)) {
            String et = String.valueOf(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()));
            if (typeId != null && !typeId.equals(et)) continue;
            if (itemId != null) {
                if (!(e instanceof ItemEntity ie)) continue;
                String id = String.valueOf(BuiltInRegistries.ITEM.getKey(ie.getItem().getItem()));
                if (!itemId.equals(id)) continue;
                count += ie.getItem().getCount(); // com item: conta a quantidade de itens, não de entidades
                if (found.size() < 10) found.add(id + " x" + ie.getItem().getCount());
            } else {
                count++;
                if (found.size() < 10) found.add(et);
            }
        }
        JsonObject expected = new JsonObject();
        if (typeId != null) expected.addProperty("type", typeId);
        if (itemId != null) expected.addProperty("item", itemId);
        boolean passed;
        if (hasNumber(c)) {
            passed = matchNumber(c, count, expected);
        } else {
            expected.addProperty("min", 1);
            passed = count >= 1;
        }
        return new Result(passed, "entities", expected, Json.obj("count", count, "sample", found), null);
    }

    private static Result nbt(ServerLevel level, JsonObject c, BlockPos origin) {
        BlockPos pos = pos(c, "pos", origin);
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) return new Result(false, "nbt", null, null, "Não há block entity em " + pos.toShortString() + ".");
        String path = Json.requireStr(c, "path");
        Tag tag = navigate(be.saveWithoutMetadata(level.registryAccess()), path);
        JsonObject expected = Json.obj("path", path);
        JsonObject actual = Json.obj("path", path);
        if (tag == null) {
            actual.addProperty("missing", true);
            boolean wantMissing = Json.bool(c, "missing", false);
            if (wantMissing) {
                expected.addProperty("missing", true);
            } else {
                for (String k : NUMBER_KEYS) if (c.has(k)) expected.add(k, c.get(k));
                if (expected.size() == 1) expected.addProperty("present", true);
            }
            return new Result(wantMissing, "nbt", expected, actual, null);
        }
        boolean passed;
        if (tag instanceof NumericTag num && hasNumber(c) && !(c.has("equals") && c.get("equals").isJsonPrimitive()
                && c.getAsJsonPrimitive("equals").isString())) {
            double v = num.box().doubleValue();
            actual.addProperty("value", num.box());
            passed = matchNumber(c, v, expected);
        } else if (c.has("equals")) {
            String want = c.get("equals").getAsString();
            String got = tag instanceof StringTag s ? s.value() : tag.toString();
            expected.addProperty("equals", want);
            actual.addProperty("value", got);
            passed = got.equals(want);
        } else {
            actual.addProperty("value", tag.toString());
            passed = true; // só existência
        }
        return new Result(passed, "nbt", expected, actual, null);
    }

    /** Campo de inspetor registrado pelo mod (EP-19): número (N) ou igualdade com texto/booleano. */
    private static Result inspector(ServerLevel level, JsonObject c, BlockPos origin) {
        BlockPos pos = pos(c, "pos", origin);
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) return new Result(false, "inspector", null, null, "Não há block entity em " + pos.toShortString() + ".");
        if (Inspectors.of(be) == null) {
            return new Result(false, "inspector", null, null, "Nenhum inspetor registrado para "
                    + BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(be.getType()) + " (o mod registra por IMC; ver docs/inspetores.md).");
        }
        String field = Json.requireStr(c, "field");
        JsonElement v = Inspectors.field(be, field);
        JsonObject expected = Json.obj("field", field);
        JsonObject actual = Json.obj("field", field);
        if (v == null) {
            actual.addProperty("missing", true);
            for (String k : NUMBER_KEYS) if (c.has(k)) expected.add(k, c.get(k));
            return new Result(false, "inspector", expected, actual, null);
        }
        actual.add("value", v);
        boolean textEquals = c.has("equals") && c.get("equals").isJsonPrimitive() && !c.getAsJsonPrimitive("equals").isNumber();
        if (!textEquals && hasNumber(c)) {
            if (!v.isJsonPrimitive() || !v.getAsJsonPrimitive().isNumber()) {
                return new Result(false, "inspector", expected, actual, "O campo '" + field + "' não é numérico.");
            }
            return new Result(matchNumber(c, v.getAsDouble(), expected), "inspector", expected, actual, null);
        }
        if (c.has("equals")) {
            expected.add("equals", c.get("equals"));
            String got = v.isJsonPrimitive() ? v.getAsString() : v.toString();
            return new Result(got.equals(c.get("equals").getAsString()), "inspector", expected, actual, null);
        }
        return new Result(true, "inspector", expected, actual, null); // só existência
    }

    /** Caminho simples: {@code a.b[2].c}. */
    static Tag navigate(CompoundTag root, String path) {
        Tag cur = root;
        for (String part : path.split("\\.")) {
            String key = part;
            Integer index = null;
            int br = part.indexOf('[');
            if (br >= 0 && part.endsWith("]")) {
                key = part.substring(0, br);
                try {
                    index = Integer.parseInt(part.substring(br + 1, part.length() - 1));
                } catch (NumberFormatException e) {
                    throw invalid("Índice inválido no caminho NBT: " + part);
                }
            }
            if (!key.isEmpty()) {
                if (!(cur instanceof CompoundTag ct) || !ct.contains(key)) return null;
                cur = ct.get(key);
            }
            if (index != null) {
                if (!(cur instanceof CollectionTag list) || index < 0 || index >= list.size()) return null;
                cur = list.get(index);
            }
        }
        return cur;
    }

    private static Result logs(JsonObject c, long afterSeq) {
        String levelName = Json.str(c, "level", "ERROR").toUpperCase(Locale.ROOT);
        boolean errorsOnly = levelName.equals("ERROR") || levelName.equals("FATAL");
        String regex = Json.str(c, "regex", null);
        Pattern pattern = null;
        if (regex != null) {
            try {
                pattern = Pattern.compile(regex);
            } catch (PatternSyntaxException e) {
                throw invalid("Regex inválida: " + e.getDescription());
            }
        }
        long count = 0;
        JsonArray sample = new JsonArray();
        for (LogCapture.Entry e : LogCapture.since(afterSeq)) {
            if (errorsOnly && !(e.level().equals("ERROR") || e.level().equals("FATAL"))) continue;
            String text = e.message() + (e.exception() == null ? "" : " | " + e.exception());
            if (pattern != null && !pattern.matcher(text).find()) continue;
            count++;
            if (sample.size() < 5) sample.add(new JsonPrimitive("[" + e.level() + "] " + e.logger() + ": " + text));
        }
        JsonObject expected = Json.obj("level", levelName);
        if (regex != null) expected.addProperty("regex", regex);
        boolean passed;
        if (hasNumber(c)) {
            passed = matchNumber(c, count, expected);
        } else if (regex != null) {
            expected.addProperty("min", 1);
            passed = count >= 1;
        } else {
            expected.addProperty("equals", 0);
            passed = count == 0;
        }
        return new Result(passed, "logs", expected, Json.obj("count", count, "sample", sample), null);
    }

    private static Result gui(JsonObject c, MenuOps.Session session) {
        boolean wantOpen = Json.bool(c, "open", true);
        AbstractContainerMenu menu = null;
        String problem = null;
        if (session == null || !session.isOpen()) {
            problem = "Nenhum menu aberto (use gui_open).";
        } else {
            try {
                menu = session.menu();
            } catch (RpcException e) {
                problem = e.getMessage();
            }
        }
        if (!wantOpen || menu == null) {
            boolean open = menu != null;
            return new Result(open == wantOpen, "gui", Json.obj("open", wantOpen), Json.obj("open", open), open == wantOpen ? null : problem);
        }
        JsonObject expected = new JsonObject();
        JsonObject actual = new JsonObject();
        String type = MenuOps.menuType(menu);
        actual.addProperty("type", type);
        boolean passed = true;
        if (c.has("type")) {
            String want = Json.str(c, "type", "");
            if (!want.contains(":")) want = "minecraft:" + want;
            expected.addProperty("type", want);
            passed = want.equals(type);
        }
        if (c.has("data")) {
            int i = Json.integer(c, "data", 0);
            List<DataSlot> data = MenuOps.dataSlots(menu);
            if (i < 0 || i >= data.size()) throw invalid("Data slot " + i + " inexistente (o menu tem " + data.size() + ").");
            if (!hasNumber(c)) throw invalid("gui.data exige equals/min/max/less_than/greater_than.");
            int value = data.get(i).get();
            expected.addProperty("data", i);
            actual.addProperty("value", value);
            passed &= matchNumber(c, value, expected);
        } else if (c.has("slot") || Json.bool(c, "carried", false)) {
            ItemStack st;
            if (c.has("slot")) {
                int i = Json.integer(c, "slot", 0);
                if (i < 0 || i >= menu.slots.size()) throw invalid("Slot " + i + " fora do menu (0.." + (menu.slots.size() - 1) + ").");
                st = menu.getSlot(i).getItem();
                expected.addProperty("slot", i);
            } else {
                st = menu.getCarried();
                expected.addProperty("carried", true);
            }
            String id = st.isEmpty() ? "minecraft:air" : String.valueOf(BuiltInRegistries.ITEM.getKey(st.getItem()));
            actual.addProperty("item", id);
            actual.addProperty("count", st.getCount());
            String item = Json.str(c, "item", null);
            String itemId = item == null ? null : item.contains(":") ? item : "minecraft:" + item;
            long count = st.isEmpty() || (itemId != null && !itemId.equals(id)) ? 0 : st.getCount();
            if (itemId != null) expected.addProperty("item", itemId);
            if (Json.bool(c, "empty", false)) {
                expected.addProperty("empty", true);
                passed &= st.isEmpty();
            } else if (hasNumber(c)) {
                passed &= matchNumber(c, count, expected);
            } else {
                expected.addProperty("min", 1);
                passed &= count >= 1;
            }
        } else {
            expected.addProperty("open", true);
        }
        return new Result(passed, "gui", expected, actual, null);
    }

    // ------------------------------------------------------------------ utilidades

    private static final List<String> NUMBER_KEYS = List.of("equals", "min", "max", "less_than", "greater_than");

    private static boolean hasNumber(JsonObject c) {
        for (String k : NUMBER_KEYS) if (Json.has(c, k)) return true;
        return false;
    }

    private static boolean matchNumber(JsonObject c, double value, JsonObject expectedOut) {
        boolean ok = true;
        for (String k : NUMBER_KEYS) {
            if (!Json.has(c, k)) continue;
            double want;
            try {
                want = c.get(k).getAsDouble();
            } catch (RuntimeException e) {
                throw invalid("'" + k + "' deve ser numérico.");
            }
            expectedOut.add(k, c.get(k));
            ok &= switch (k) {
                case "equals" -> value == want;
                case "min" -> value >= want;
                case "max" -> value <= want;
                case "less_than" -> value < want;
                default -> value > want;
            };
        }
        return ok;
    }

    private static BlockPos pos(JsonObject c, String key, BlockPos origin) {
        int[] p = Json.requirePos(c, key);
        return origin.offset(p[0], p[1], p[2]);
    }

    private static Direction side(JsonObject c) {
        String s = Json.str(c, "side", null);
        if (s == null || s.equalsIgnoreCase("none")) return null;
        Direction d = Direction.byName(s.toLowerCase(Locale.ROOT));
        if (d == null) throw invalid("Lado inválido: " + s);
        return d;
    }

    private static RpcException invalid(String msg) {
        return new RpcException(ErrorCode.INVALID_ARGUMENT, msg);
    }
}
