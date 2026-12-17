package dev.craftai.protocol;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/** Utilitários mínimos para montar e ler JSON sem depender de mapeamento por reflexão. */
public final class Json {
    private Json() {}

    public static JsonObject obj(Object... keyValues) {
        if (keyValues.length % 2 != 0) throw new IllegalArgumentException("Pares chave/valor incompletos");
        JsonObject o = new JsonObject();
        for (int i = 0; i < keyValues.length; i += 2) {
            String key = (String) keyValues[i];
            Object v = keyValues[i + 1];
            if (v == null) continue;
            if (v instanceof JsonElement e) o.add(key, e);
            else if (v instanceof Number n) o.addProperty(key, n);
            else if (v instanceof Boolean b) o.addProperty(key, b);
            else o.addProperty(key, v.toString());
        }
        return o;
    }

    public static JsonArray arr(Iterable<? extends JsonElement> items) {
        JsonArray a = new JsonArray();
        items.forEach(a::add);
        return a;
    }

    public static boolean has(JsonObject o, String key) {
        return o != null && o.has(key) && !o.get(key).isJsonNull();
    }

    public static String str(JsonObject o, String key, String def) {
        return has(o, key) ? o.get(key).getAsString() : def;
    }

    public static int integer(JsonObject o, String key, int def) {
        if (!has(o, key)) return def;
        try {
            return o.get(key).getAsInt();
        } catch (RuntimeException e) {
            throw new RpcException(ErrorCode.INVALID_ARGUMENT, "Parâmetro '" + key + "' deve ser inteiro.");
        }
    }

    public static boolean bool(JsonObject o, String key, boolean def) {
        return has(o, key) ? o.get(key).getAsBoolean() : def;
    }

    public static String requireStr(JsonObject o, String key) {
        String v = str(o, key, null);
        if (v == null) throw new RpcException(ErrorCode.INVALID_ARGUMENT, "Parâmetro obrigatório ausente: " + key);
        return v;
    }

    public static int requireInt(JsonObject o, String key) {
        if (!has(o, key)) throw new RpcException(ErrorCode.INVALID_ARGUMENT, "Parâmetro obrigatório ausente: " + key);
        return integer(o, key, 0);
    }

    /** Lê uma posição [x, y, z]. */
    public static int[] pos(JsonObject o, String key) {
        if (!has(o, key)) return null;
        JsonElement e = o.get(key);
        if (!e.isJsonArray() || e.getAsJsonArray().size() != 3) {
            throw new RpcException(ErrorCode.INVALID_ARGUMENT, "Parâmetro '" + key + "' deve ser [x, y, z].");
        }
        JsonArray a = e.getAsJsonArray();
        try {
            return new int[] {a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt()};
        } catch (RuntimeException ex) {
            throw new RpcException(ErrorCode.INVALID_ARGUMENT, "Parâmetro '" + key + "' deve conter inteiros.");
        }
    }

    public static int[] requirePos(JsonObject o, String key) {
        int[] p = pos(o, key);
        if (p == null) throw new RpcException(ErrorCode.INVALID_ARGUMENT, "Parâmetro obrigatório ausente: " + key + " ([x, y, z])");
        return p;
    }

    public static JsonArray pos(int x, int y, int z) {
        JsonArray a = new JsonArray();
        a.add(x);
        a.add(y);
        a.add(z);
        return a;
    }
}
