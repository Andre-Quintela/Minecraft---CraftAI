package dev.craftai.example;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

/**
 * Bugs plantáveis para validar que o CraftAI detecta regressões.
 * Ativados por {@code -Dcraftai_example.bugs=single_output,free_energy}
 * (ou {@code -Pcraftai_example.bugs=...} na task Gradle). Nunca ativos por padrão.
 */
public enum BugFlags {
    /** Produz 1 pó por minério em vez de 2. */
    SINGLE_OUTPUT,
    /** Processa sem consumir energia. */
    FREE_ENERGY,
    /** Progresso não é salvo no NBT (perde ao recarregar o chunk). */
    PROGRESS_NOT_SAVED,
    /** Ignora saída cheia e destrói o excedente. */
    VOID_OVERFLOW,
    /** Leva 100 ticks em vez de 200. */
    FAST_PROCESSING,
    /** A GUI aceita qualquer item na entrada (o filtro de receita só vale para a automação). */
    GUI_ACCEPTS_ANY,
    /** O triturador não registra ticker: o block entity nunca processa (erro comum ao esquecer getTicker). */
    NO_TICK;

    public static final String PROPERTY = "craftai_example.bugs";
    private static final Set<BugFlags> ACTIVE = parse(System.getProperty(PROPERTY, ""));

    static Set<BugFlags> parse(String raw) {
        EnumSet<BugFlags> set = EnumSet.noneOf(BugFlags.class);
        Arrays.stream(raw.split(","))
                .map(s -> s.trim().toUpperCase(Locale.ROOT))
                .filter(s -> !s.isEmpty())
                .forEach(s -> {
                    try {
                        set.add(valueOf(s));
                    } catch (IllegalArgumentException e) {
                        CraftAIExample.LOG.warn("Bug flag desconhecida ignorada: {}", s);
                    }
                });
        return set;
    }

    public static Set<BugFlags> active() {
        return ACTIVE;
    }

    public boolean on() {
        return ACTIVE.contains(this);
    }
}
