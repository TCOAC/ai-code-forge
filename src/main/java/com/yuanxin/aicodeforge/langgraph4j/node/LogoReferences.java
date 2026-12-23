package com.yuanxin.aicodeforge.langgraph4j.node;

import com.yuanxin.aicodeforge.langgraph4j.model.ImageResource;
import com.yuanxin.aicodeforge.langgraph4j.model.enums.ImageCategoryEnum;
import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/** Give the model short aliases. Bind real filenames after generation, before review/build. */
final class LogoReferences {
    private static final String ROOT = "/api/static/logos/";
    private static final Set<String> SKIP = Set.of("node_modules", ".git", "dist", "target");
    private static final Pattern SOURCE = Pattern.compile(".*[.](html?|vue|[jt]sx?|css|scss)$");
    private static final Pattern SINGLE = Pattern.compile(ROOT + "[a-zA-Z0-9_-]+[.]png");

    // Some models draw their own logo in place of the supplied file. Only replace explicitly
    // marked logo SVGs, preserving their CSS hooks and leaving unrelated graphics intact.
    private static final Pattern LOGO_SVG = Pattern.compile(
            "(?is)<svg\\b([^>]*?\\s(?:class|id)\\s*=\\s*([\"'])(?:[^\"']*\\s)?logo(?:\\s[^\"']*)?\\2[^>]*)>.*?</svg\\s*>");
    private static final Pattern DISPLAY_ATTRS = Pattern.compile(
            "(?i)\\s(?:class|id|width|height|style)\\s*=\\s*(?:\"[^\"]*\"|'[^']*')");

    private static String bindLogo(String source, String url) {
        String result = SINGLE.matcher(source).replaceAll(url);
        if (result.contains(url)) return result;
        var svg = LOGO_SVG.matcher(result);
        if (!svg.find()) return result;
        var attributes = DISPLAY_ATTRS.matcher(svg.group(1));
        StringBuilder img = new StringBuilder("<img");
        while (attributes.find()) img.append(attributes.group());
        img.append(" src=\"").append(url).append("\" alt=\"Logo\" />");
        return svg.replaceFirst(java.util.regex.Matcher.quoteReplacement(img.toString()));
    }

    static boolean isLocalLogo(ImageResource image) {
        return image.getCategory() == ImageCategoryEnum.LOGO && image.getUrl() != null
                && image.getUrl().matches(ROOT + "[a-f0-9-]{36}[.]png");
    }

    static String alias(int number) {
        return ROOT + "logo-" + number + ".png";
    }

    static void resolve(Path root, List<ImageResource> images) throws IOException {
        if (images == null) return;
        List<String> logos = images.stream().filter(LogoReferences::isLocalLogo).map(ImageResource::getUrl).toList();
        if (logos.isEmpty()) return;
        Files.walkFileTree(root, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                return SKIP.contains(dir.getFileName().toString())
                        ? FileVisitResult.SKIP_SUBTREE : FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                if (attrs.isRegularFile() && SOURCE.matcher(file.getFileName().toString()).matches()) {
                    String original = Files.readString(file);
                    String code = original;
                    if (logos.size() == 1) {
                        code = bindLogo(code, logos.getFirst());
                    } else {
                        for (int i = 0; i < logos.size(); i++) {
                            code = code.replace(alias(i + 1), logos.get(i));
                        }
                    }
                    if (!original.equals(code)) Files.writeString(file, code);
                }
                return FileVisitResult.CONTINUE;
            }
        });
    }
}
