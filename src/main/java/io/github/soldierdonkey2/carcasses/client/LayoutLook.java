package io.github.soldierdonkey2.carcasses.client;

import io.github.soldierdonkey2.carcasses.CarcassState;
import io.github.soldierdonkey2.carcasses.Looks;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;

/** A look that a layout draws, with the names it knows. The first is drawn for any other. */
record LayoutLook(String name, List<String> names) {
    String of(CarcassState state) {
        String saved = Looks.of(state, name);
        if (saved != null && names.contains(saved)) {
            return saved;
        }
        if (saved != null) {
            CarcassLayouts.warnOnce(List.of(state.species(), name, saved),
                    "[Carcasses] the layout of {} has no {}={}; drawn as {}", state.species(), name, saved,
                    names.get(0));
        }
        return names.get(0);
    }

    /** Holds for one name of a look, or with {@code not} for every other. */
    record Test(LayoutLook look, String name, boolean not) {
        /** Whether it holds for the look that is drawn first. */
        boolean holdsForFirst() {
            return look.names.get(0).equals(name) != not;
        }

        boolean holds(CarcassState state) {
            return look.of(state).equals(name) != not;
        }
    }

    /** A texture or colour for each name of a look, or a single one under "" without a look. */
    record Values<T>(@Nullable LayoutLook look, Map<String, T> values) {
        static <T> Values<T> single(T value) {
            return new Values<>(null, Map.of("", value));
        }

        T of(CarcassState state) {
            return values.get(look == null ? "" : look.of(state));
        }
    }
}
