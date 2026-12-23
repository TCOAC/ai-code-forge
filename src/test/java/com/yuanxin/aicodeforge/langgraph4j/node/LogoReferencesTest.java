package com.yuanxin.aicodeforge.langgraph4j.node;

import com.yuanxin.aicodeforge.langgraph4j.model.ImageResource;
import com.yuanxin.aicodeforge.langgraph4j.model.enums.ImageCategoryEnum;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.assertEquals;

class LogoReferencesTest {
    @TempDir Path dir;

    private ImageResource logo() {
        return ImageResource.builder().category(ImageCategoryEnum.LOGO)
                .url("/api/static/logos/" + UUID.randomUUID() + ".png").build();
    }

    @Test
    void repairsMistypedNameWithoutChangingOtherImages() throws Exception {
        ImageResource image = logo();
        Path file = dir.resolve("index.html");
        Files.writeString(file, "<img src='/api/static/logos/a12b.png'><img src='photo.png'>");
        LogoReferences.resolve(dir, List.of(image));
        assertEquals("<img src='" + image.getUrl() + "'><img src='photo.png'>", Files.readString(file));
    }

    @Test
    void bindsAnExplicitLogoSvgButKeepsOtherArtwork() throws Exception {
        ImageResource image = logo();
        Path file = dir.resolve("index.html");
        String icon = "<svg class='icon'><circle/></svg>";
        Files.writeString(file, icon + "<svg class=\"logo\" viewBox=\"0 0 240 240\"><path/></svg>");
        LogoReferences.resolve(dir, List.of(image));
        assertEquals(icon + "<img class=\"logo\" src=\"" + image.getUrl() + "\" alt=\"Logo\" />",
                Files.readString(file));
    }

    @Test
    void resolvesMultipleLogosByOrderAndSkipsDependencies() throws Exception {
        ImageResource first = logo(), second = logo();
        String input = LogoReferences.alias(2) + " " + LogoReferences.alias(1);
        Path file = Files.createDirectory(dir.resolve("src")).resolve("App.vue");
        Path dependency = Files.createDirectory(dir.resolve("node_modules")).resolve("index.js");
        Files.writeString(file, input);
        Files.writeString(dependency, input);
        LogoReferences.resolve(dir, List.of(first, second));
        assertEquals(second.getUrl() + " " + first.getUrl(), Files.readString(file));
        assertEquals(input, Files.readString(dependency));
    }
}
