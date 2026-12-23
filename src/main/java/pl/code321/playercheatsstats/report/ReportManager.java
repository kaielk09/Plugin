package pl.code321.playercheatsstats.report;

import pl.code321.playercheatsstats.config.ConfigurationManager;
import pl.code321.playercheatsstats.model.*;
import pl.code321.playercheatsstats.util.Format;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.RejectedExecutionException;

public class ReportManager implements AutoCloseable {
    private final File folder;
    private final ConfigurationManager config;
    /** Report generation is isolated from the common pool and has a strict queue bound. */
    private final ThreadPoolExecutor reportWorker = new ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS,
            new ArrayBlockingQueue<>(8), runnable -> {
                Thread thread = new Thread(runnable, "PCS-ReportWriter");
                thread.setDaemon(true);
                return thread;
            }, new ThreadPoolExecutor.AbortPolicy());

    public ReportManager(File folder, ConfigurationManager config) {
        this.folder = folder;
        this.config = config;
    }

    /** File names of this player's reports, newest first. */
    public List<String> list(UUID uuid) {
        String[] names = folder.list((dir, name) -> name.startsWith(uuid.toString()) && name.endsWith(".html"));
        if (names == null) return List.of();
        return Arrays.stream(names).sorted(Comparator.reverseOrder()).toList();
    }

    public CompletableFuture<String> generate(ProfileData data) {
        CompletableFuture<String> result = new CompletableFuture<>();
        try {
            reportWorker.execute(() -> {
                try {
                    Files.createDirectories(folder.toPath());
                    String name = data.profile().uuid() + "_" + System.currentTimeMillis() + ".html";
                    Files.writeString(folder.toPath().resolve(name), html(data), StandardCharsets.UTF_8);
                    result.complete(name);
                } catch (IOException error) {
                    result.completeExceptionally(new java.io.UncheckedIOException(error));
                } catch (Throwable error) {
                    result.completeExceptionally(error);
                }
            });
        } catch (RejectedExecutionException rejected) {
            result.completeExceptionally(rejected);
        }
        return result;
    }

    @Override
    public void close() {
        reportWorker.shutdown();
        try {
            if (!reportWorker.awaitTermination(2, TimeUnit.SECONDS)) reportWorker.shutdownNow();
        } catch (InterruptedException interrupted) {
            reportWorker.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    private String html(ProfileData data) {
        var profile = data.profile();
        var score = data.score();
        StringBuilder out = new StringBuilder("<!doctype html><html><head><meta charset=\"utf-8\"><title>PCS ")
                .append(escape(profile.name()))
                .append("</title><style>body{background:#111;color:#ddd;font-family:sans-serif;margin:2em}"
                        + "table{border-collapse:collapse;margin-bottom:2em}td,th{border:1px solid #444;padding:4px 10px}"
                        + "</style></head><body><h1>PlayerCHEATSstats: ")
                .append(escape(profile.name())).append("</h1><p>UUID: ").append(profile.uuid())
                .append("<br>").append(Format.date(System.currentTimeMillis()))
                .append("<br>").append(plain("gui.not-proof")).append("</p>");
        out.append("<h2>").append(plain("gui.profile")).append("</h2><p>")
                .append(plain("gui.first-join", Format.date(profile.firstJoin()))).append("<br>")
                .append(plain("gui.last-join", Format.date(profile.lastJoin()))).append("<br>")
                .append(plain("gui.playtime", Format.duration(profile.playtime()))).append("<br>")
                .append(plain("gui.sessions", profile.sessions())).append("</p>");
        out.append("<h2>CSS: ").append(score.score()).append("%</h2><p>")
                .append(plain("gui.confidence", score.confidence())).append("<br>")
                .append(plain("gui.observations", score.observations())).append("</p><table>");
        for (CategoryScore c : score.categories().values()) {
            row(out, plain("category." + c.category()), c.score() + "%", c.confidence() + "%",
                    String.valueOf(c.observations()));
        }
        out.append("</table><h2>").append(plain("gui.score-history")).append("</h2><table>");
        for (var s : data.history()) row(out, Format.date(s.time()), s.score() + "%", s.confidence() + "%");
        out.append("</table><h2>").append(plain("gui.session")).append("</h2><table>");
        for (var s : data.sessions()) row(out, Format.date(s.start()), Format.duration(s.end() - s.start()));
        out.append("</table><h2>").append(plain("gui.tab.EVIDENCE")).append("</h2><table>");
        for (Evidence e : data.evidence()) {
            row(out, "#" + e.id(), Format.date(e.time()), plain("category." + e.category()),
                    plain("anomaly." + e.type()), Format.percent(e.severity()) + "%",
                    Format.percent(e.quality()) + "%", escape(e.context()), "+" + (int) e.impact());
        }
        return out.append("</table></body></html>").toString();
    }

    private String plain(String key, Object... args) {
        return escape(config.text(key, args).replaceAll("&[0-9a-fk-or]", ""));
    }

    private static void row(StringBuilder out, String... cells) {
        out.append("<tr>");
        for (String cell : cells) out.append("<td>").append(cell).append("</td>");
        out.append("</tr>");
    }

    public static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}