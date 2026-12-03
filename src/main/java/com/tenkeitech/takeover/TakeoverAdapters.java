/*
 * SPDX-FileCopyrightText: 2026 TenkeiTech
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.tenkeitech.takeover;

import java.util.Collections;
import java.util.List;

/** Explicit built-in families, rather than a configurable generic recipe/machine discovery framework. */
public final class TakeoverAdapters {

    public static final TakeoverAdapter ASSEMBLER = new AssemblerTakeoverAdapter();
    private static final List<TakeoverAdapter> FAMILIES = Collections.singletonList(ASSEMBLER);

    private TakeoverAdapters() {}

    public static List<TakeoverAdapter> all() {
        return FAMILIES;
    }

    public static TakeoverAdapter byId(String id) {
        for (TakeoverAdapter adapter : FAMILIES) if (adapter.id()
            .equals(id)) return adapter;
        return null;
    }
}
