package com.yuanxin.aicodeforge.service.impl;

import cn.hutool.core.io.FileUtil;
import com.yuanxin.aicodeforge.constant.AppConstant;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/** Generate a local cover for a published snapshot without a remote object store. */
final class LocalCover {
    private LocalCover() {}

    static String capture(String browser, String url) {
        if (!url.matches("http://127[.]0[.]0[.]1:8181/[a-zA-Z0-9]{6}/")) {
            throw new IllegalArgumentException("本地截图仅限本机发布的应用");
        }
        Path profile = null;
        Process chrome = null;
        try {
            Path covers = Files.createDirectories(Path.of(AppConstant.CODE_OUTPUT_ROOT_DIR, "covers"));
            String filename = UUID.randomUUID() + ".png";
            Path file = covers.resolve(filename);
            profile = Files.createTempDirectory("forge-cover-");
            chrome = new ProcessBuilder(browser, "--headless", "--disable-gpu", "--no-first-run",
                    "--user-data-dir=" + profile, "--window-size=1200,750", "--virtual-time-budget=3000",
                    "--screenshot=" + file, url)
                    .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
            if (!chrome.waitFor(45, TimeUnit.SECONDS) || chrome.exitValue() != 0
                    || !Files.isRegularFile(file) || Files.size(file) == 0) {
                throw new IOException("未能保存截图");
            }
            return "/api/static/covers/" + filename;
        } catch (IOException e) {
            throw new IllegalStateException("本地截图失败", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("本地截图已取消", e);
        } finally {
            if (chrome != null && chrome.isAlive()) chrome.destroyForcibly();
            if (profile != null) FileUtil.del(profile.toFile());
        }
    }
}
