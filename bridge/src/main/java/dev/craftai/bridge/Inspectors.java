package dev.craftai.bridge;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dev.craftai.protocol.ErrorCode;
import dev.craftai.protocol.Json;
import dev.craftai.protocol.RpcException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;
import java.util.function.Function;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.fml.InterModComms;
import net.neoforged.fml.event.lifecycle.InterModProcessEvent;

/**
 * Inspetores semânticos (EP-19, vault: Inspeção de Mods de Terceiros): o mod registra campos nomeados e ações para os
 * seus block entities <b>sem depender do CraftAI</b>, por IMC com tipos do JDK e do Minecraft. Sem a ponte instalada, a
 * mensagem é simplesmente descartada pelo NeoForge.
 *
 * <pre>{@code
 * // no construtor do mod: modBus.addListener(InterModEnqueueEvent.class, e -> ...)
 * InterModComms.sendTo("craftai_bridge", "inspector", () -> Map.of(
 *     "blockEntity", ModContent.CRUSHER_BE.get(),                       // BlockEntityType ou "modid:id"
 *     "fields", (Function<BlockEntity, Map<String, ?>>) be -> Map.of("progress", ((CrusherBlockEntity) be).progress()),
 *     "actions", Map.of("reset", (BiFunction<BlockEntity, Map<String, Object>, Object>) (be, args) -> ...),
 *     "actionDocs", Map.of("reset", "Zera o progresso")));
 * }</pre>
 *
 * Valores aceitos nos campos e retornos de ação: números, booleanos, textos, enums, {@link ItemStack}, Map, List/arrays
 * e null; o resto vira {@code toString()}.
 */
final class Inspectors {
    static final String IMC_METHOD = "inspector";

    record Inspector(String mod, Function<BlockEntity, Map<String, ?>> fields,
                     Map<String, BiFunction<BlockEntity, Map<String, Object>, ?>> actions, Map<String, String> docs) {}

    /** Por id do tipo de block entity ("modid:id"). */
    private static final Map<String, Inspector> BY_TYPE = new ConcurrentHashMap<>();

    private Inspectors() {}

    @SuppressWarnings("unchecked")
    static void process(InterModProcessEvent event) {
        InterModComms.getMessages(CraftAIBridge.MODID, IMC_METHOD::equals).forEach(msg -> {
            try {
                Object raw = msg.messageSupplier().get();
                if (!(raw instanceof Map<?, ?> m)) throw new IllegalArgumentException("a mensagem deve ser um Map");
                Object type = m.get("blockEntity");
                String id = type instanceof BlockEntityType<?> t ? String.valueOf(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(t))
                        : type == null ? null : type.toString();
                if (id == null || id.equals("null")) throw new IllegalArgumentException("'blockEntity' ausente ou não registrado");
                Object fields = m.get("fields");
                if (fields != null && !(fields instanceof Function<?, ?>)) throw new IllegalArgumentException("'fields' deve ser Function");
                Map<String, BiFunction<BlockEntity, Map<String, Object>, ?>> actions = new LinkedHashMap<>();
                if (m.get("actions") instanceof Map<?, ?> am) {
                    for (var en : am.entrySet()) {
                        if (!(en.getValue() instanceof BiFunction<?, ?, ?> fn)) {
                            throw new IllegalArgumentException("ação '" + en.getKey() + "' deve ser BiFunction");
                        }
                        actions.put(String.valueOf(en.getKey()), (BiFunction<BlockEntity, Map<String, Object>, ?>) fn);
                    }
                }
                Map<String, String> docs = new LinkedHashMap<>();
                if (m.get("actionDocs") instanceof Map<?, ?> dm) dm.forEach((k, v) -> docs.put(String.valueOf(k), String.valueOf(v)));
                BY_TYPE.put(id, new Inspector(msg.senderModId(), (Function<BlockEntity, Map<String, ?>>) fields, actions, docs));
                CraftAIBridge.LOGGER.info("[CraftAI] Inspetor de {} registrado por {} ({} ação(ões)).", id, msg.senderModId(), actions.size());
            } catch (RuntimeException e) {
                CraftAIBridge.LOGGER.warn("[CraftAI] Inspetor inválido enviado por {}: {}", msg.senderModId(), e.getMessage());
            }
        });
    }

    static Inspector of(BlockEntity be) {
        return be == null ? null : BY_TYPE.get(String.valueOf(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(be.getType())));
    }

    /** Bloco {@code inspector} do {@code inspect}: campos atuais e ações disponíveis. */
    static JsonObject describe(BlockEntity be) {
        Inspector in = of(be);
        if (in == null) return null;
        JsonObject out = Json.obj("mod", in.mod());
        try {
            out.add("fields", fields(in, be));
        } catch (RuntimeException e) {
            out.addProperty("fieldsError", e.getClass().getSimpleName() + ": " + e.getMessage());
        }
        JsonArray actions = new JsonArray();
        in.actions().keySet().forEach(name -> {
            JsonObject a = Json.obj("name", name);
            if (in.docs().containsKey(name)) a.addProperty("doc", in.docs().get(name));
            actions.add(a);
        });
        out.add("actions", actions);
        return out;
    }

    static JsonObject fields(Inspector in, BlockEntity be) {
        JsonObject out = new JsonObject();
        if (in.fields() == null) return out;
        Map<String, ?> values = in.fields().apply(be);
        if (values != null) values.forEach((k, v) -> out.add(k, toJson(v, 0)));
        return out;
    }

    /** Valor de um campo, com caminho pontuado para mapas aninhados ({@code tank.amount}); null se ausente. */
    static JsonElement field(BlockEntity be, String path) {
        Inspector in = of(be);
        if (in == null) return null;
        JsonElement cur = fields(in, be);
        for (String part : path.split("\\.")) {
            if (cur == null || !cur.isJsonObject() || !cur.getAsJsonObject().has(part)) return null;
            cur = cur.getAsJsonObject().get(part);
        }
        return cur;
    }

    static JsonElement action(BlockEntity be, String action, JsonObject args) {
        Inspector in = of(be);
        if (in == null) {
            throw new RpcException(ErrorCode.INVALID_ARGUMENT, "Nenhum inspetor registrado para este block entity. O mod precisa "
                    + "registrar um por IMC (método 'inspector'); veja docs/inspetores.md do CraftAI.");
        }
        var fn = in.actions().get(action);
        if (fn == null) {
            throw new RpcException(ErrorCode.INVALID_ARGUMENT, "Ação '" + action + "' inexistente. Disponíveis: " + in.actions().keySet());
        }
        Map<String, Object> a = new LinkedHashMap<>();
        if (args != null) args.entrySet().forEach(en -> a.put(en.getKey(), fromJson(en.getValue())));
        Object result;
        try {
            result = fn.apply(be, a);
        } catch (RuntimeException e) {
            throw new RpcException(ErrorCode.INVALID_ARGUMENT, "A ação '" + action + "' do mod " + in.mod() + " falhou: "
                    + e.getClass().getSimpleName() + ": " + e.getMessage());
        }
        be.setChanged();
        return toJson(result, 0);
    }

    static JsonElement toJson(Object v, int depth) {
        if (v == null) return JsonNull.INSTANCE;
        if (depth > 8) return new JsonPrimitive(String.valueOf(v));
        if (v instanceof Boolean b) return new JsonPrimitive(b);
        if (v instanceof Number n) return new JsonPrimitive(n);
        if (v instanceof CharSequence || v instanceof Character) return new JsonPrimitive(v.toString());
        if (v instanceof Enum<?> e) return new JsonPrimitive(e.name().toLowerCase(java.util.Locale.ROOT));
        if (v instanceof ItemStack st) {
            return st.isEmpty() ? Json.obj("item", "minecraft:air", "count", 0)
                    : Json.obj("item", String.valueOf(BuiltInRegistries.ITEM.getKey(st.getItem())), "count", st.getCount());
        }
        if (v instanceof Map<?, ?> m) {
            JsonObject o = new JsonObject();
            m.forEach((k, x) -> o.add(String.valueOf(k), toJson(x, depth + 1)));
            return o;
        }
        if (v instanceof Iterable<?> it) {
            JsonArray a = new JsonArray();
            it.forEach(x -> a.add(toJson(x, depth + 1)));
            return a;
        }
        if (v.getClass().isArray()) {
            JsonArray a = new JsonArray();
            int n = java.lang.reflect.Array.getLength(v);
            for (int i = 0; i < n; i++) a.add(toJson(java.lang.reflect.Array.get(v, i), depth + 1));
            return a;
        }
        return new JsonPrimitive(String.valueOf(v));
    }

    /** Argumentos JSON → tipos do JDK: números inteiros viram Long (ou Integer se couber), decimais Double. */
    static Object fromJson(JsonElement e) {
        if (e == null || e.isJsonNull()) return null;
        if (e.isJsonPrimitive()) {
            JsonPrimitive p = e.getAsJsonPrimitive();
            if (p.isBoolean()) return p.getAsBoolean();
            if (p.isString()) return p.getAsString();
            double d = p.getAsDouble();
            if (d == Math.rint(d) && Math.abs(d) < Long.MAX_VALUE) {
                long l = (long) d;
                return l >= Integer.MIN_VALUE && l <= Integer.MAX_VALUE ? (Object) (int) l : (Object) l;
            }
            return d;
        }
        if (e.isJsonArray()) {
            List<Object> l = new java.util.ArrayList<>();
            e.getAsJsonArray().forEach(x -> l.add(fromJson(x)));
            return l;
        }
        Map<String, Object> m = new LinkedHashMap<>();
        e.getAsJsonObject().entrySet().forEach(en -> m.put(en.getKey(), fromJson(en.getValue())));
        return m;
    }
}
