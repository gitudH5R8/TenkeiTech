/*
 * SPDX-FileCopyrightText: 2026 TenkeiTech
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.tenkeitech.takeover;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.Future;

import com.tenkeitech.TenkeiTech;

/** Server-thread diagnostics only: no extra inventory scans, Future.get(), or persisted state. */
public final class TakeoverPlanTrace {

    public enum Span {
        ACCESS,
        RECIPE_LOOKUP,
        ROUTE,
        BEGIN_JOB,
        PREVIEW_UPDATE,
        NATIVE_SYNC,
        PATTERN_EVENT,
        SUBMIT
    }

    private final String task;
    private final Map<Span, long[]> spans = new EnumMap<>(Span.class);
    private final Map<String, Long> waits = new LinkedHashMap<>();
    private long started, lastReport, firstTick, lastTick, updates, calculationStarted;
    private int attempts, resets;
    private boolean active, calculated, ready, finished;
    private String status = "created";

    TakeoverPlanTrace(String task) {
        this.task = task;
    }

    public void open(String recipe, String location, long tick) {
        active = true;
        started = lastReport = System.nanoTime();
        firstTick = lastTick = tick;
        event("created recipe=" + recipe + " hub=" + location);
    }

    public void record(Span span, long since) {
        if (!active || finished) return;
        long elapsed = System.nanoTime() - since;
        long[] values = spans.computeIfAbsent(span, ignored -> new long[3]);
        values[0]++;
        values[1] += elapsed;
        values[2] = Math.max(values[2], elapsed);
    }

    public void waiting(String reason) {
        if (!active || finished || ready) return;
        status = reason;
        waits.put(reason, waits.getOrDefault(reason, 0L) + 1);
    }

    public void begin() {
        attempts++;
        calculated = false;
        calculationStarted = System.nanoTime();
        status = "begin-ae-job";
        event("begin-ae-job attempt=" + attempts);
    }

    public void scheduled(Future<?> future) {
        event(
            "ae-job-scheduled future=" + (future == null ? "null"
                : future.getClass()
                    .getName()));
    }

    public void calculated() {
        if (calculated) return;
        calculated = true;
        status = "ae-future-complete";
        event("ae-future-complete waitMs=" + millis(System.nanoTime() - calculationStarted));
    }

    public void reset() {
        resets++;
        calculated = false;
        event("calculation-reset");
    }

    public void ready(String job, boolean simulation, long bytes) {
        if (ready) return;
        ready = true;
        status = "plan-sent";
        event("plan-sent job=" + job + " simulation=" + simulation + " bytes=" + bytes);
    }

    public void progress(long tick) {
        lastTick = tick;
        updates++;
        if (active && !finished && !ready && System.nanoTime() - lastReport >= 5_000_000_000L) event("progress");
    }

    public void finish(String reason) {
        if (!active || finished) return;
        event(reason);
        finished = true;
    }

    private void event(String event) {
        if (!active || finished) return;
        lastReport = System.nanoTime();
        StringBuilder detail = new StringBuilder();
        for (Map.Entry<Span, long[]> entry : spans.entrySet()) {
            long[] values = entry.getValue();
            detail.append(' ')
                .append(entry.getKey())
                .append("[calls=")
                .append(values[0])
                .append(",totalMs=")
                .append(millis(values[1]))
                .append(",maxMs=")
                .append(millis(values[2]))
                .append(']');
        }
        TenkeiTech.LOG.info(
            "[GTTakeoverPlan] task={} event={} elapsedMs={} worldTicks={} updates={} status={} attempts={} resets={} waits={} spans:{}",
            task,
            event,
            millis(lastReport - started),
            lastTick - firstTick,
            updates,
            status,
            attempts,
            resets,
            waits,
            detail);
    }

    public static long millis(long nanos) {
        return nanos / 1_000_000;
    }
}
