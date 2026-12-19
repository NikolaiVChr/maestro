package com.digero.tools;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Checks whether concurrent lookups of G9 can observe incomplete Note tables.
 * Run from the repository root with JDK 21 or later after compiling Maestro.
 *
 * java src/com/digero/tools/VerifyNoteRace.java target/classes [rounds]
 */
public class VerifyNoteRace {
    private static final int THREADS = 8;
    private static final int DEFAULT_ROUNDS = 250;
    private static final String NOTE_CLASS = "com.digero.common.midi.Note";

    private enum Lookup {
        MIDI("fromId", int.class),
        ABC("fromAbc", String.class);

        final String methodName;
        final Class<?> parameterType;

        Lookup(String methodName, Class<?> parameterType) {
            this.methodName = methodName;
            this.parameterType = parameterType;
        }
    }

    private enum Mode {
        COLD, WARM
    }

    public static void main(String[] args) throws Exception {
        Path classes = Path.of(args.length > 0 ? args[0] : "target/classes").toRealPath();
        int rounds = args.length > 1 ? Integer.parseInt(args[1]) : DEFAULT_ROUNDS;
        if (rounds < 1) {
            throw new IllegalArgumentException("Expected positive round count");
        }

        Path file = classes.resolve("com/digero/common/midi/Note.class");
        if (!Files.isRegularFile(file)) {
            throw new IllegalArgumentException("Missing " + file);
        }
        System.out.println("Java " + Runtime.version() + " | " + file);

        URL location = classes.toUri().toURL();
        try (var pool = Executors.newFixedThreadPool(THREADS)) {
            for (Lookup lookup : Lookup.values()) {
                runScenario(pool, location, lookup, Mode.COLD, rounds);
                runScenario(pool, location, lookup, Mode.WARM, rounds);
            }
        }
    }

    /**
     * Runs a single scenario consisting of multiple rounds of concurrent lookups.
     *
     * @param pool     the executor service for running concurrent tasks
     * @param location the URL of the compiled classes
     * @param lookup   the type of lookup to perform (MIDI or ABC)
     * @param mode     the mode of the scenario (COLD or WARM)
     * @param rounds   the number of rounds to run
     * @throws Exception if an error occurs during execution
     */
    private static void runScenario(ExecutorService pool, URL location, Lookup lookup,
            Mode mode, int rounds) throws Exception {
        long totalNulls = 0;
        long totalExceptions = 0;
        int affectedRounds = 0;

        for (int round = 1; round <= rounds; round++) {
            RoundResult result = runRound(pool, location, lookup, mode);
            if (result.exceptions > 0 && totalExceptions == 0) {
                result.firstException.printStackTrace(System.out);
            }
            if (result.nulls + result.exceptions > 0) {
                if (affectedRounds == 0) {
                    result.printExample(round, lookup);
                }
                affectedRounds++;
            }
            totalNulls += result.nulls;
            totalExceptions += result.exceptions;
        }

        System.out.printf("%s %-4s: %d/%d null, %d exceptions, %d/%d affected rounds%n",
                lookup.methodName, mode == Mode.COLD ? "cold" : "warm",
                totalNulls, (long) rounds * THREADS, totalExceptions, affectedRounds, rounds);
        if (mode == Mode.WARM && affectedRounds > 0) {
            throw new AssertionError("Warm control failed");
        }
    }

    /**
     * Runs a single round of concurrent lookups for the specified scenario.
     *
     * @param pool     the executor service for running concurrent tasks
     * @param location the URL of the compiled classes
     * @param lookup   the type of lookup to perform (MIDI or ABC)
     * @param mode     the mode of the scenario (COLD or WARM)
     * @return the result of the round
     * @throws Exception if an error occurs during execution
     */
    private static RoundResult runRound(ExecutorService pool, URL location, Lookup lookup,
            Mode mode) throws Exception {
        // A fresh class loader gives each round independent static lookup tables.
        try (var loader = new URLClassLoader(new URL[] { location }, null)) {
            Class<?> note = Class.forName(NOTE_CLASS, true, loader);
            Object g9 = note.getField("G9").get(null);
            Object key = lookup == Lookup.MIDI ? 127 : note.getField("abc").get(g9);
            Method method = note.getMethod(lookup.methodName, lookup.parameterType);

            // In the warm control, finish one lookup before releasing the workers.
            if (mode == Mode.WARM && method.invoke(null, key) != g9) {
                throw new AssertionError("Single-thread lookup failed for " + key);
            }

            var barrier = new CyclicBarrier(THREADS);
            Callable<Object> worker = () -> {
                barrier.await();
                return method.invoke(null, key);
            };

            var result = new RoundResult(key);
            for (var future : pool.invokeAll(Collections.nCopies(THREADS, worker))) {
                try {
                    result.recordValue(future.get(), g9);
                } catch (ExecutionException failure) {
                    result.recordFailure(failure);
                }
            }
            return result;
        }
    }

    // Only the coordinating thread collects results, after all workers finish.
    private static final class RoundResult {
        private final Object key;
        private int nulls;
        private int exceptions;
        private RuntimeException firstException;

        RoundResult(Object key) {
            this.key = key;
        }

        void recordValue(Object value, Object expected) {
            if (value == null) {
                nulls++;
            } else if (value != expected) {
                throw new AssertionError("Expected G9, got " + value);
            }
        }

        void recordFailure(ExecutionException failure) throws ExecutionException {
            // Count only runtime exceptions thrown by Note itself.
            if (!(failure.getCause() instanceof InvocationTargetException invocation)
                    || !(invocation.getCause() instanceof RuntimeException cause)) {
                throw failure;
            }
            if (firstException == null) {
                firstException = cause;
            }
            exceptions++;
        }

        void printExample(int round, Lookup lookup) {
            System.out.printf("  Round %d: %s(%s) expected G9, got %d null, %d exceptions and %d G9%n",
                    round, lookup.methodName, key, nulls, exceptions, THREADS - nulls - exceptions);
        }
    }
}
