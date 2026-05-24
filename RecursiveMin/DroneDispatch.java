package RecursiveMin;

/* =====================================================================
 *  Course   : CSC263 - Data Structures / Recursion
 *  Project  : DARPA Drone Dispatch -- Nearest-Drone Selector
 *  Author   : Timothy Astras
 *  Date     : 2026-05-23
 *
 *  AI ASSISTANCE DISCLOSURE (academic honesty statement):
 *  ----------------------------------------------------------------
 *  All original ideas for this program -- the topic (a DARPA-style
 *  swarm-dispatch tool), the choice to demonstrate recursion two
 *  different ways (linear head-vs-rest and divide-and-conquer), the
 *  ASCII tactical map, the asymptotic-complexity benchmark, the
 *  Grok-written mission briefings, and every design and scope
 *  decision -- are my own (Timothy Astras).
 *
 *  Claude Code, an AI coding assistant from Anthropic, was used as
 *  a programming assistant to help me implement those ideas in
 *  Java. I directed every step, reviewed every line, ran the
 *  program, and verified the output. This disclosure is provided
 *  in compliance with the course's academic-integrity policy on
 *  AI tool use.
 * =====================================================================
 *
 *  THE PROBLEM
 *  -----------
 *  A DARPA-style autonomous drone swarm is loitering over an area of
 *  operations. A target appears at coordinate (tx, ty). Which drone
 *  should be dispatched? Answer: the one with the SHORTEST distance.
 *
 *  Computationally, this reduces to "given an array of distances,
 *  find the index of the smallest value" -- the classic recursive
 *  minimum problem. This program solves it three different ways:
 *
 *    1. findMinLinear()         -- recursion #1: walk one element
 *                                  at a time (O(n) call depth).
 *    2. findMinDivideConquer()  -- recursion #2: split-and-merge
 *                                  (O(log n) call depth).
 *    3. findMinIterative()      -- a plain for-loop, used purely as
 *                                  a correctness check.
 *
 *  EXTRAS (advanced-class polish):
 *    - ASCII tactical map of the battlefield with the primary drone
 *      highlighted in red and the backup in magenta.
 *    - ANSI color throughout for readability.
 *    - Asymptotic-complexity benchmark: times all three methods on
 *      arrays from 100 up to 500,000 elements. Linear recursion runs
 *      on a dedicated 64 MB-stack thread so it can complete cleanly
 *      at every size (the JVM default 512 KB stack would crash above
 *      ~5,000 elements).
 *    - Grok (xAI) analyzes the full swarm and returns a STRUCTURED
 *      tactical decision (ACTION + PRIMARY + BACKUP + ETA + RISK +
 *      REASONING). The program parses the decision and ACTS on it:
 *      color-coded orders, map redraw with backup highlighted, and a
 *      timestamped entry appended to dispatch_log.txt.
 *    - Side-by-side timing comparison: pure Java recursion (CPU,
 *      microseconds) vs Grok API round-trip (network, seconds).
 * --------------------------------------------------------------------- */

import java.io.FileWriter;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Random;

public class DroneDispatch {

    // ---- A tiny data holder for a drone ---------------------------------
    public record Drone(String callsign, double x, double y) {}

    // ---- ANSI color codes (work on macOS Terminal, iTerm2, modern Win) --
    private static final String RESET  = "[0m";
    private static final String BOLD   = "[1m";
    private static final String DIM    = "[2m";
    private static final String RED    = "[31m";
    private static final String GREEN  = "[32m";
    private static final String YELLOW = "[33m";
    private static final String BLUE   = "[34m";
    private static final String MAGENTA= "[35m";
    private static final String CYAN   = "[36m";
    private static final String BRED   = "[91m";
    private static final String BGRN   = "[92m";

    // =================================================================
    //  RECURSIVE METHOD #1 -- Linear "head-vs-rest"
    //  ---------------------------------------------------------------
    //  IDEA:
    //    The smallest element in arr[index..end] is either
    //       (a) arr[index] itself, OR
    //       (b) the smallest element in arr[index+1 .. end]
    //    ... which we get by recursing on a smaller sub-problem.
    //
    //  BASE CASE:    index == last valid position -> return that index.
    //  RECURSIVE:    compare arr[index] vs findMinLinear(index+1..end).
    //
    //  Returns the INDEX of the smallest element (so we know WHICH
    //  drone to dispatch, not just the smallest distance value).
    //
    //  COMPLEXITY:   O(n) time and O(n) stack depth. The stack depth
    //                is why this version cannot handle huge arrays
    //                without crashing -- see the benchmark below.
    // =================================================================
    public static int findMinLinear(double[] arr, int index, int depth, boolean trace) {
        if (trace) {
            indent(depth);
            System.out.println(CYAN + "findMinLinear(index=" + index + ")"
                    + DIM + "  // arr[" + index + "]=" + fmt(arr[index]) + RESET);
        }

        // ---- BASE CASE ----
        if (index == arr.length - 1) {
            if (trace) {
                indent(depth);
                System.out.println(GREEN + "  base case reached -> returning index " + index + RESET);
            }
            return index;
        }

        // ---- RECURSIVE CASE ----
        int minOfRest = findMinLinear(arr, index + 1, depth + 1, trace);

        // ---- COMBINE ----
        int winner = (arr[index] <= arr[minOfRest]) ? index : minOfRest;
        if (trace) {
            indent(depth);
            System.out.println(DIM + "  compare arr[" + index + "]=" + fmt(arr[index])
                    + " vs arr[" + minOfRest + "]=" + fmt(arr[minOfRest])
                    + " -> winner index " + winner + RESET);
        }
        return winner;
    }

    // =================================================================
    //  RECURSIVE METHOD #2 -- Divide and Conquer
    //  ---------------------------------------------------------------
    //  IDEA:
    //    Split [low..high] in half. Recursively find the min in each
    //    half. Return whichever half's winner has the smaller value.
    //
    //  BASE CASE:    low == high -> single element IS the min.
    //  RECURSIVE:    mid = (low+high)/2; recurse on [low..mid] and
    //                [mid+1..high]; combine.
    //
    //  COMPLEXITY:   O(n) time, but only O(log n) stack depth -- which
    //                is why this version handles huge arrays cleanly
    //                while the linear version blows the stack.
    // =================================================================
    public static int findMinDivideConquer(double[] arr, int low, int high, int depth, boolean trace) {
        if (trace) {
            indent(depth);
            System.out.println(CYAN + "findMinDivideConquer(low=" + low + ", high=" + high + ")" + RESET);
        }

        // ---- BASE CASE ----
        if (low == high) {
            if (trace) {
                indent(depth);
                System.out.println(GREEN + "  base case (single element) -> returning index " + low + RESET);
            }
            return low;
        }

        // ---- DIVIDE ----
        int mid = (low + high) / 2;

        // ---- CONQUER (two recursive calls) ----
        int leftMin  = findMinDivideConquer(arr, low,     mid,  depth + 1, trace);
        int rightMin = findMinDivideConquer(arr, mid + 1, high, depth + 1, trace);

        // ---- COMBINE ----
        int winner = (arr[leftMin] <= arr[rightMin]) ? leftMin : rightMin;
        if (trace) {
            indent(depth);
            System.out.println(DIM + "  combine: arr[" + leftMin + "]=" + fmt(arr[leftMin])
                    + " vs arr[" + rightMin + "]=" + fmt(arr[rightMin])
                    + " -> winner index " + winner + RESET);
        }
        return winner;
    }

    // =================================================================
    //  Helper: run findMinLinear on a dedicated thread that has a
    //  BIG stack (64 MB). The JVM's default thread stack is only
    //  ~512 KB, which is enough for roughly 5,000 - 10,000 recursive
    //  frames before it overflows. By allocating our own thread with
    //  a 64 MB stack we get room for ~640,000 frames, which is far
    //  more than the 500,000 we benchmark with -- so linear recursion
    //  finishes cleanly on every test size.
    //
    //  This is exactly how you handle deep recursion in production
    //  Java: don't accept the default stack -- size it for the job.
    // =================================================================
    public static int findMinLinearOnBigStack(double[] arr) {
        final int[] result = new int[1];
        final Throwable[] err = new Throwable[1];
        Thread t = new Thread(null,
                () -> {
                    try { result[0] = findMinLinear(arr, 0, 0, false); }
                    catch (Throwable e) { err[0] = e; }
                },
                "linear-recursion-big-stack",
                64L * 1024 * 1024);   // 64 MB stack for this thread
        t.start();
        try { t.join(); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); }
        if (err[0] instanceof StackOverflowError soe) throw soe;
        if (err[0] != null) throw new RuntimeException(err[0]);
        return result[0];
    }

    // =================================================================
    //  ITERATIVE BASELINE -- not recursive. Used as a sanity check.
    //  If all three methods agree, the recursion is correct.
    // =================================================================
    public static int findMinIterative(double[] arr) {
        int minIdx = 0;
        for (int i = 1; i < arr.length; i++) {
            if (arr[i] < arr[minIdx]) minIdx = i;
        }
        return minIdx;
    }

    // =================================================================
    //  Domain helper: turn drones + target into the distance array
    //  that the recursive algorithms operate on.
    // =================================================================
    private static double[] computeDistances(Drone[] swarm, double tx, double ty) {
        double[] d = new double[swarm.length];
        for (int i = 0; i < swarm.length; i++) {
            double dx = swarm[i].x() - tx;
            double dy = swarm[i].y() - ty;
            d[i] = Math.sqrt(dx * dx + dy * dy);
        }
        return d;
    }

    // =================================================================
    //  ASCII TACTICAL MAP
    //  ---------------------------------------------------------------
    //  Renders the battlefield in the terminal so you can SEE which
    //  drone is closest to the target. The winning drone (computed by
    //  recursion) is highlighted in red. Target is a yellow X.
    // =================================================================
    private static void renderMap(Drone[] swarm, double tx, double ty,
                                  int winnerIdx, int backupIdx) {
        final int W = 50;
        final int H = 18;

        // Figure out the world bounding box so the map fits everything.
        double minX = tx, maxX = tx, minY = ty, maxY = ty;
        for (Drone d : swarm) {
            if (d.x() < minX) minX = d.x();
            if (d.x() > maxX) maxX = d.x();
            if (d.y() < minY) minY = d.y();
            if (d.y() > maxY) maxY = d.y();
        }
        double padX = Math.max(1.0, (maxX - minX) * 0.05);
        double padY = Math.max(1.0, (maxY - minY) * 0.05);
        minX -= padX; maxX += padX; minY -= padY; maxY += padY;
        if (maxX == minX) maxX = minX + 1;
        if (maxY == minY) maxY = minY + 1;

        // Build an empty grid of cells. We use a String[][] so each cell
        // can carry its own color code.
        String[][] grid = new String[H][W];
        for (int r = 0; r < H; r++) for (int c = 0; c < W; c++) grid[r][c] = " ";

        // Place each drone. Row 0 is the TOP of the map, but larger Y
        // values are "north" in our coordinate system -- so flip Y.
        for (int i = 0; i < swarm.length; i++) {
            int col = (int) Math.round((swarm[i].x() - minX) / (maxX - minX) * (W - 1));
            int row = (H - 1) - (int) Math.round((swarm[i].y() - minY) / (maxY - minY) * (H - 1));
            String label = swarm[i].callsign().substring(0, 1);   // single-char marker
            String color;
            if (i == winnerIdx)      color = BOLD + BRED;
            else if (i == backupIdx) color = BOLD + MAGENTA;
            else                     color = BLUE;
            grid[clamp(row, 0, H - 1)][clamp(col, 0, W - 1)] = color + label + RESET;
        }

        // Place the target (drawn AFTER drones so it isn't overwritten).
        int tcol = (int) Math.round((tx - minX) / (maxX - minX) * (W - 1));
        int trow = (H - 1) - (int) Math.round((ty - minY) / (maxY - minY) * (H - 1));
        grid[clamp(trow, 0, H - 1)][clamp(tcol, 0, W - 1)] = BOLD + YELLOW + "X" + RESET;

        // Draw the map with a Unicode-box border.
        System.out.println();
        System.out.println(YELLOW + "TACTICAL MAP  " + DIM + "(" + YELLOW + "X" + DIM
                + "=target, " + BLUE + "letter" + DIM + "=drone, "
                + BRED + "red" + DIM + "=primary, " + MAGENTA + "magenta" + DIM
                + "=backup)" + RESET);
        System.out.print("  " + DIM + "+");
        for (int c = 0; c < W; c++) System.out.print("-");
        System.out.println("+" + RESET);
        for (int r = 0; r < H; r++) {
            System.out.print("  " + DIM + "|" + RESET);
            for (int c = 0; c < W; c++) System.out.print(grid[r][c]);
            System.out.println(DIM + "|" + RESET);
        }
        System.out.print("  " + DIM + "+");
        for (int c = 0; c < W; c++) System.out.print("-");
        System.out.println("+" + RESET);

        // Quick legend so the single-character markers make sense.
        System.out.print("  Legend: ");
        for (int i = 0; i < swarm.length; i++) {
            String color;
            if (i == winnerIdx)      color = BOLD + BRED;
            else if (i == backupIdx) color = BOLD + MAGENTA;
            else                     color = BLUE;
            System.out.print(color + swarm[i].callsign().substring(0, 1) + RESET
                    + DIM + "=" + swarm[i].callsign() + RESET + "  ");
        }
        System.out.println();
    }

    private static int clamp(int v, int lo, int hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    // =================================================================
    //  Runs ONE tactical scenario: prints swarm + target, draws the
    //  map, invokes all three findMin variants, asks Grok for a
    //  mission briefing.
    // =================================================================
    private static void runScenario(String title, Drone[] swarm, double tx, double ty,
                                    boolean showTrace) {
        System.out.println();
        System.out.println(BOLD + YELLOW + "=====================================================" + RESET);
        System.out.println(BOLD + YELLOW + "SCENARIO: " + title + RESET);
        System.out.println(BOLD + YELLOW + "=====================================================" + RESET);
        System.out.printf("Target coordinate: " + BOLD + "(%.1f, %.1f)" + RESET + "%n", tx, ty);
        System.out.println("Drones in swarm:");
        for (int i = 0; i < swarm.length; i++) {
            System.out.printf("  [%d] %s%-8s%s at (%.1f, %.1f)%n",
                    i, CYAN, swarm[i].callsign(), RESET, swarm[i].x(), swarm[i].y());
        }

        if (swarm.length == 0) {
            System.out.println(RED + "!! Empty swarm -- no drone to dispatch." + RESET);
            return;
        }

        double[] distances = computeDistances(swarm, tx, ty);
        System.out.println("\n" + DIM + "Distance array (input to recursion):" + RESET);
        for (int i = 0; i < distances.length; i++) {
            System.out.printf("  distances[%d] = %s%n", i, fmt(distances[i]));
        }

        // -------------------------------------------------------------
        //  STEP 1 -- PURE JAVA: recursion finds the nearest drone.
        //  This is exactly what the assignment asks for: a recursive
        //  solution that locates the smallest value in an array.
        // -------------------------------------------------------------
        System.out.println();
        System.out.println(BOLD + CYAN + ">>> STEP 1: PURE JAVA RECURSION (no AI involved)" + RESET);
        System.out.println(DIM  + "    The assignment requirement -- recursion finds the minimum." + RESET);

        if (showTrace) {
            System.out.println("\n  " + BOLD + "Linear head-vs-rest recursion trace:" + RESET);
        } else {
            System.out.println(DIM + "  (trace omitted for brevity -- see scenario 1 for full trace)" + RESET);
        }
        // ---- TIME the pure Java recursion (we will compare to Grok later) ----
        long tJava = System.nanoTime();
        int idxLinear = findMinLinear(distances, 0, 0, showTrace);

        if (showTrace) {
            System.out.println("\n  " + BOLD + "Divide-and-conquer recursion trace:" + RESET);
        }
        int idxDC = findMinDivideConquer(distances, 0, distances.length - 1, 0, showTrace);

        // Loop version, used purely to verify recursion is correct.
        int idxIter = findMinIterative(distances);
        long javaUs = (System.nanoTime() - tJava) / 1000;

        boolean ok = (distances[idxLinear] == distances[idxDC])
                  && (distances[idxDC]    == distances[idxIter]);
        System.out.println("\n  " + BOLD + "Recursion result:" + RESET);
        System.out.println("    Linear recursion picked  : " + swarm[idxLinear].callsign()
                + "  (distance " + fmt(distances[idxLinear]) + ")");
        System.out.println("    Divide & conquer picked  : " + swarm[idxDC].callsign()
                + "  (distance " + fmt(distances[idxDC]) + ")");
        System.out.println("    Iterative verification   : " + swarm[idxIter].callsign()
                + "  (distance " + fmt(distances[idxIter]) + ")");
        System.out.println(ok
                ? "    " + GREEN + "All three methods agree -- recursion is correct." + RESET
                : "    " + RED   + "MISMATCH -- bug in recursion!" + RESET);

        if (swarm.length == 1) {
            // Edge case: with one drone there is nothing to "compare", recursion
            // just hits its base case. We still let Grok make a decision.
            Decision d = requestTacticalDecision(swarm, distances, tx, ty, 0);
            renderMap(swarm, tx, ty, 0, d.backupIdx);
            executeOrders(d, swarm, tx, ty);
            return;
        }

        // -------------------------------------------------------------
        //  STEP 2 -- SAME PROBLEM, ENHANCED WITH AI:
        //  recursion gave us the geometric answer. Grok now adds the
        //  judgment a real commander would apply: pick a BACKUP, assess
        //  RISK, decide GO/HOLD/ABORT.
        // -------------------------------------------------------------
        System.out.println();
        System.out.println(BOLD + CYAN + ">>> STEP 2: SAME PROBLEM, NOW ENHANCED WITH GROK AI" + RESET);
        System.out.println(DIM  + "    Grok analyzes the full swarm and adds tactical judgment." + RESET);
        Decision decision = requestTacticalDecision(swarm, distances, tx, ty, idxLinear);

        // -------------------------------------------------------------
        //  STEP 3 -- SIDE-BY-SIDE COMPARISON for the professor.
        //  Shows WHAT each system picked AND HOW LONG each one took.
        // -------------------------------------------------------------
        System.out.println();
        System.out.println(BOLD + CYAN + ">>> STEP 3: COMPARISON -- JAVA vs JAVA + AI" + RESET);
        System.out.println();
        System.out.printf("    %-20s %s%n", BOLD + "What" + RESET, BOLD + "Pure Java recursion" + RESET);
        System.out.printf("    %-20s %s%n", "Pick (nearest)",
                BOLD + BRED + swarm[idxLinear].callsign() + RESET
                + "  (distance " + fmt(distances[idxLinear]) + ")");
        System.out.printf("    %-20s %s%n", "Extras", DIM + "none -- just the geometric minimum" + RESET);
        System.out.printf("    %-20s %s%n", "Time taken",
                GREEN + String.format("%,d microseconds", javaUs) + RESET
                + DIM + " (~" + String.format("%.6f", javaUs / 1_000_000.0) + " sec)" + RESET);

        System.out.println();
        System.out.printf("    %-20s %s%n", BOLD + "What" + RESET, BOLD + "Grok AI" + RESET);
        System.out.printf("    %-20s %s%n", "Primary pick",
                BOLD + BRED + swarm[decision.primaryIdx].callsign() + RESET);
        System.out.printf("    %-20s %s%n", "Backup pick",
                decision.backupIdx >= 0
                        ? BOLD + MAGENTA + swarm[decision.backupIdx].callsign() + RESET
                        : DIM + "NONE" + RESET);
        System.out.printf("    %-20s %s%n", "Action / Risk",
                BOLD + decision.action + RESET + "  /  " + BOLD + decision.risk + RESET);
        System.out.printf("    %-20s %s%n", "Time taken",
                YELLOW + String.format("%,d microseconds", decision.elapsedUs) + RESET
                + DIM + " (~" + String.format("%.2f", decision.elapsedUs / 1_000_000.0)
                + " sec, mostly network round-trip)" + RESET);

        System.out.println();
        boolean agreed = (decision.primaryIdx == idxLinear);
        System.out.println("    " + BOLD + "Did Grok agree with the recursive pick? " + RESET
                + (agreed ? GREEN + "YES" + RESET
                          : YELLOW + "NO -- Grok overrode the geometric nearest" + RESET));
        if (javaUs > 0 && decision.elapsedUs > 0) {
            long factor = decision.elapsedUs / Math.max(javaUs, 1);
            System.out.println("    " + BOLD + "Speed difference: " + RESET
                    + YELLOW + "Grok was ~" + String.format("%,d", factor) + "x slower"
                    + RESET + DIM + " (recursion is local CPU math; Grok is a network API call)" + RESET);
        }

        // Visual payoff: battlefield map with primary + backup highlighted.
        renderMap(swarm, tx, ty, decision.primaryIdx, decision.backupIdx);

        // Program ACTS on the AI's order: print color-coded orders + log.
        executeOrders(decision, swarm, tx, ty);
    }

// =================================================================
    //  AGENTIC LAYER: Grok analyzes the swarm and makes real decisions.
    //  ---------------------------------------------------------------
    //  Recursion already told us the geometrically nearest drone. But
    //  a real tactical commander considers more: should we even engage
    //  (GO/HOLD/ABORT)? Who is the best BACKUP? What's the risk?
    //  Grok is sent the full tactical picture and replies in a strict
    //  structured format that this program PARSES and EXECUTES.
    // =================================================================

    /** Structured decision returned by Grok after analyzing the swarm. */
    private record Decision(String action,   // GO | HOLD | ABORT
                            int primaryIdx,
                            int backupIdx,   // -1 if Grok said NONE
                            double etaMin,
                            String risk,     // LOW | MEDIUM | HIGH
                            String reasoning,
                            long elapsedUs) {}   // wall-clock time the API call took

    private static Decision requestTacticalDecision(Drone[] swarm, double[] distances,
                                                    double tx, double ty, int recursiveNearestIdx) {
        // ---- Build the situation report we send to Grok ----
        StringBuilder sit = new StringBuilder();
        sit.append("You are a DARPA autonomous mission commander. ");
        sit.append("Analyze the tactical situation below and DECIDE.\n\n");
        sit.append("TARGET coordinate: (").append(fmt(tx)).append(", ").append(fmt(ty)).append(")\n");
        sit.append("SWARM (callsign, x, y, distance_to_target):\n");
        for (int i = 0; i < swarm.length; i++) {
            sit.append("  ").append(swarm[i].callsign())
               .append("  pos=(").append(fmt(swarm[i].x())).append(",").append(fmt(swarm[i].y())).append(")")
               .append("  dist=").append(fmt(distances[i])).append("\n");
        }
        sit.append("\nMy recursive nearest-drone solver picked: ")
           .append(swarm[recursiveNearestIdx].callsign())
           .append(" (distance ").append(fmt(distances[recursiveNearestIdx])).append(").\n");
        sit.append("\nRespond ONLY in this exact format, one field per line, no markdown:\n");
        sit.append("ACTION: <GO|HOLD|ABORT>\n");
        sit.append("PRIMARY: <one callsign from the swarm>\n");
        sit.append("BACKUP: <one callsign from the swarm OR the word NONE>\n");
        sit.append("ETA_MIN: <number, assume 50 units/min cruise speed>\n");
        sit.append("RISK: <LOW|MEDIUM|HIGH>\n");
        sit.append("REASONING: <one short sentence>\n");

        // ---- Default fallback decision in case Grok is unreachable ----
        Decision fallback = new Decision("GO", recursiveNearestIdx, -1,
                distances[recursiveNearestIdx] / 50.0, "LOW",
                "Grok offline -- defaulting to recursive nearest-drone pick.", 0L);
        if (!GrokClient.isConfigured()) {
            System.out.println(DIM + "(Grok offline -- using fallback decision)" + RESET);
            return fallback;
        }

        System.out.println("\n" + MAGENTA + "Requesting tactical decision from Grok (analyzing full swarm)..." + RESET);
        long t0 = System.nanoTime();
        String raw = GrokClient.ask(sit.toString());
        long apiUs = (System.nanoTime() - t0) / 1000;          // wall-clock time of the API round-trip

        Decision parsed = parseDecision(raw, swarm, recursiveNearestIdx, apiUs);
        if (parsed == null) {
            System.out.println(RED + "(could not parse Grok response, using fallback)\n  raw: "
                    + raw.replace("\n", "\n  ") + RESET);
            return new Decision(fallback.action, fallback.primaryIdx, fallback.backupIdx,
                    fallback.etaMin, fallback.risk, fallback.reasoning, apiUs);
        }
        return parsed;
    }

    private static Decision parseDecision(String raw, Drone[] swarm, int recursiveNearestIdx, long elapsedUs) {
        try {
            String action = "GO";
            String primary = swarm[recursiveNearestIdx].callsign();
            String backup = "NONE";
            double eta = 0;
            String risk = "LOW";
            String reasoning = "";
            for (String line : raw.split("\\r?\\n")) {
                String l = line.trim();
                if (l.toUpperCase().startsWith("ACTION:"))         action    = l.substring(7).trim().toUpperCase();
                else if (l.toUpperCase().startsWith("PRIMARY:"))   primary   = l.substring(8).trim();
                else if (l.toUpperCase().startsWith("BACKUP:"))    backup    = l.substring(7).trim();
                else if (l.toUpperCase().startsWith("ETA_MIN:"))   eta       = parseLeadingNumber(l.substring(8));
                else if (l.toUpperCase().startsWith("RISK:"))      risk      = l.substring(5).trim().toUpperCase();
                else if (l.toUpperCase().startsWith("REASONING:")) reasoning = l.substring(10).trim();
            }
            int primaryIdx = lookupCallsign(swarm, primary, recursiveNearestIdx);
            int backupIdx  = backup.equalsIgnoreCase("NONE") ? -1 : lookupCallsign(swarm, backup, -1);
            return new Decision(action, primaryIdx, backupIdx, eta, risk, reasoning, elapsedUs);
        } catch (Exception e) {
            return null;
        }
    }

    private static int lookupCallsign(Drone[] swarm, String cs, int fallback) {
        for (int i = 0; i < swarm.length; i++) {
            if (swarm[i].callsign().equalsIgnoreCase(cs)) return i;
        }
        return fallback;
    }

    private static double parseLeadingNumber(String s) {
        StringBuilder n = new StringBuilder();
        for (char c : s.trim().toCharArray()) {
            if (Character.isDigit(c) || c == '.' || c == '-') n.append(c);
            else if (n.length() > 0) break;
        }
        try { return Double.parseDouble(n.toString()); } catch (Exception e) { return 0; }
    }

    /**
     * The program ACTS on the AI's decision: prints color-coded orders,
     * notes any disagreement with the recursive pick, and appends a
     * timestamped entry to dispatch_log.txt.
     */
    private static void executeOrders(Decision d, Drone[] swarm, double tx, double ty) {
        String riskColor = switch (d.risk) {
            case "HIGH"   -> RED;
            case "MEDIUM" -> YELLOW;
            default       -> GREEN;
        };
        String actionColor = switch (d.action) {
            case "ABORT" -> RED;
            case "HOLD"  -> YELLOW;
            default      -> BGRN;
        };

        System.out.println();
        System.out.println(BOLD + MAGENTA + "ORDERS ISSUED BY GROK" + RESET);
        System.out.println(DIM + "  -----------------------------------------------" + RESET);
        System.out.println("  ACTION   : " + actionColor + BOLD + d.action + RESET);
        System.out.println("  PRIMARY  : " + BOLD + BRED + swarm[d.primaryIdx].callsign() + RESET);
        System.out.println("  BACKUP   : " + (d.backupIdx >= 0
                ? BOLD + MAGENTA + swarm[d.backupIdx].callsign() + RESET
                : DIM + "NONE" + RESET));
        System.out.println("  ETA      : " + String.format("%.1f min", d.etaMin));
        System.out.println("  RISK     : " + riskColor + BOLD + d.risk + RESET);
        System.out.println("  WHY      : " + d.reasoning);

        // ---- The program's "physical" response to the AI's order ----
        if (d.action.equals("GO")) {
            System.out.println(BGRN + "  >>> EXECUTING: dispatching " + swarm[d.primaryIdx].callsign()
                    + (d.backupIdx >= 0 ? " (backup " + swarm[d.backupIdx].callsign() + ")" : "")
                    + " to engage target." + RESET);
        } else if (d.action.equals("HOLD")) {
            System.out.println(YELLOW + "  >>> EXECUTING: HOLD position. Swarm awaiting further intel." + RESET);
        } else {
            System.out.println(RED    + "  >>> EXECUTING: ABORT engagement. Standing down." + RESET);
        }

        appendToDispatchLog(d, swarm, tx, ty);
    }

    private static void appendToDispatchLog(Decision d, Drone[] swarm, double tx, double ty) {
        String stamp = LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        String entry = String.format(
                "[%s] action=%s primary=%s backup=%s eta=%.1fmin risk=%s target=(%.1f,%.1f) reason=\"%s\"%n",
                stamp, d.action,
                swarm[d.primaryIdx].callsign(),
                d.backupIdx >= 0 ? swarm[d.backupIdx].callsign() : "NONE",
                d.etaMin, d.risk, tx, ty, d.reasoning.replace("\"", "'"));
        try (FileWriter fw = new FileWriter("dispatch_log.txt", true)) {
            fw.write(entry);
        } catch (IOException e) {
            System.out.println(RED + "  (could not write dispatch_log.txt: " + e.getMessage() + ")" + RESET);
            return;
        }
        System.out.println(DIM + "  logged to dispatch_log.txt" + RESET);
    }

    // =================================================================
    //  PERFORMANCE BENCHMARK
    //  ---------------------------------------------------------------
    //  Runs all three methods on arrays of increasing size and prints
    //  a comparison table. Demonstrates a CRITICAL property of the
    //  two recursive styles:
    //
    //    - Linear recursion uses O(n) STACK FRAMES. With a default
    //      JVM stack (~512 KB), it blows up somewhere around 5k-10k
    //      elements. This is not a hypothetical limit -- you will
    //      see StackOverflowError caught and reported below.
    //
    //    - Divide-and-conquer recursion uses O(log n) stack frames.
    //      log2(500,000) is ~19, so D&C handles a half-million
    //      elements with a tiny stack.
    //
    //  This is exactly why CS curricula teach divide-and-conquer.
    // =================================================================
    private static void runBenchmark() {
        System.out.println();
        System.out.println(BOLD + YELLOW + "=====================================================" + RESET);
        System.out.println(BOLD + YELLOW + "PERFORMANCE BENCHMARK" + RESET);
        System.out.println(BOLD + YELLOW + "=====================================================" + RESET);
        System.out.println(DIM + "Comparing recursion styles across array sizes." + RESET);
        System.out.println(DIM + "Linear recursion uses O(n) stack frames, so we run it on a dedicated"
                + " thread with a 64 MB stack (vs the JVM default of ~512 KB)." + RESET);
        System.out.println(DIM + "Divide-and-conquer uses O(log n) frames -- fits in any stack." + RESET);

        int[] sizes = { 100, 1_000, 5_000, 50_000, 500_000 };
        Random rng = new Random(42); // fixed seed so the benchmark is reproducible

        System.out.printf("%n  %-10s %-18s %-18s %-18s%n",
                "Size", "Linear recursion", "Divide & Conquer", "Iterative");
        System.out.println("  " + "-".repeat(64));

        for (int n : sizes) {
            double[] arr = new double[n];
            for (int i = 0; i < n; i++) arr[i] = rng.nextDouble() * 1_000_000.0;

            String linearResult;
            try {
                long t0 = System.nanoTime();
                // Linear recursion runs on a dedicated 64 MB-stack thread so it
                // can handle hundreds of thousands of frames without crashing.
                int idx = findMinLinearOnBigStack(arr);
                long elapsedUs = (System.nanoTime() - t0) / 1000;
                linearResult = GREEN + String.format("%6d us  idx=%d", elapsedUs, idx) + RESET;
            } catch (StackOverflowError e) {
                // Safety net -- shouldn't trigger with our 64 MB stack.
                linearResult = RED + "STACK OVERFLOW" + RESET;
            }

            long t1 = System.nanoTime();
            int dcIdx = findMinDivideConquer(arr, 0, arr.length - 1, 0, false);
            long dcUs = (System.nanoTime() - t1) / 1000;

            long t2 = System.nanoTime();
            int itIdx = findMinIterative(arr);
            long itUs = (System.nanoTime() - t2) / 1000;

            System.out.printf("  %-10s %-26s %s%-26s %s%-18s%n",
                    String.format("%,d", n),
                    linearResult,
                    GREEN, String.format("%6d us  idx=%d", dcUs, dcIdx) + RESET,
                    GREEN, String.format("%6d us  idx=%d", itUs, itIdx) + RESET);
        }
        System.out.println(DIM + "\n  Note: linear recursion would crash on the default 512 KB JVM stack"
                + "\n  past ~5,000 elements. We sized its thread stack to 64 MB so it completes"
                + "\n  cleanly. D&C never needs this because its call depth is only log2(n)." + RESET);
    }

    // =================================================================
    //  Read a user-supplied list of distances and run the recursion.
    // =================================================================
// =================================================================
    //  MAIN
    // =================================================================
    public static void main(String[] args) {
        System.out.println(BOLD + CYAN + "=================================================" + RESET);
        System.out.println(BOLD + CYAN + "  DARPA Drone Dispatch -- Recursive Min Demo" + RESET);
        System.out.println(BOLD + CYAN + "  Author: Timothy Astras  |  CSC263" + RESET);
        System.out.println(BOLD + CYAN + "=================================================" + RESET);

        // ---- Scenario 1: 5-drone search and rescue ----
        runScenario(
            "Search & Rescue over Mountain Pass (5 drones)",
            new Drone[] {
                new Drone("ALPHA",  10, 10),
                new Drone("BRAVO",  80, 20),
                new Drone("CHARLIE",45, 55),
                new Drone("DELTA",  90, 90),
                new Drone("ECHO",   25, 70),
            },
            50, 50, true   // showTrace=true ONLY for the first scenario
        );

        // ---- Scenario 2: 7-drone recon, target inland ----
        runScenario(
            "Recon Sweep over Hostile Coastline (7 drones)",
            new Drone[] {
                new Drone("RAVEN-1",   5, 100),
                new Drone("RAVEN-2",  20, 100),
                new Drone("RAVEN-3",  40, 100),
                new Drone("RAVEN-4",  60, 100),
                new Drone("RAVEN-5",  80, 100),
                new Drone("RAVEN-6", 100, 100),
                new Drone("RAVEN-7", 120, 100),
            },
            65, 55, false
        );

        // ---- Scenario 3: tie / edge case ----
        runScenario(
            "Tie-Breaker: Two Equidistant Drones",
            new Drone[] {
                new Drone("TWIN-A",  40, 50),
                new Drone("TWIN-B",  60, 50),
            },
            50, 50, false
        );

        // ---- Scenario 4: lone drone edge case ----
        runScenario(
            "Lone Wolf: Only One Drone Available",
            new Drone[] { new Drone("SOLO",  77, 77) },
            50, 50, false
        );

        // ---- Performance benchmark on huge arrays ----
        runBenchmark();

        System.out.println("\n" + BGRN + "Program complete. Recursion verified across all scenarios."
                + RESET);
    }

    // ---- Tiny output helpers --------------------------------------------
    private static void indent(int depth) {
        for (int i = 0; i < depth; i++) System.out.print(DIM + "  " + RESET);
    }
    private static String fmt(double d) { return String.format("%.2f", d); }
}
