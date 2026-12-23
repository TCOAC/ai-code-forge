package com.yuanxin.aicodeforge.langgraph4j.tools;

import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.yuanxin.aicodeforge.langgraph4j.model.ImageResource;
import com.yuanxin.aicodeforge.langgraph4j.model.enums.ImageCategoryEnum;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 图片搜索工具（根据关键词搜索内容图片）
 */
@Slf4j
@Component
public class ImageSearchTool {

    private static final String PEXELS_API_URL = "https://api.pexels.com/v1/search";

    @Value("${pexels.api-key}")
    private String pexelsApiKey;

    @Tool("搜索内容相关的图片，用于网站内容展示")
    public List<ImageResource> searchContentImages(@P("搜索关键词") String query) {
        List<ImageResource> imageList = new ArrayList<>();
        if (query == null || query.trim().isEmpty()) return imageList;
        if (pexelsApiKey == null || pexelsApiKey.isBlank() || pexelsApiKey.trim().startsWith("<")) {
            return searchOpenverse(query.trim());
        }
        int searchCount = 12;
        // 调用 API，注意释放资源
        try (HttpResponse response = HttpRequest.get(PEXELS_API_URL)
                .header("Authorization", pexelsApiKey)
                .form("query", query)
                .form("per_page", searchCount)
                .form("page", 1)
                .timeout(12000)
                .setFollowRedirects(false)
                .execute()) {
            if (response.isOk()) {
                JSONObject result = JSONUtil.parseObj(response.body());
                JSONArray photos = result.getJSONArray("photos");
                for (int i = 0; i < photos.size(); i++) {
                    JSONObject photo = photos.getJSONObject(i);
                    JSONObject src = photo.getJSONObject("src");
                    imageList.add(ImageResource.builder()
                            .category(ImageCategoryEnum.CONTENT)
                            .description(photo.getStr("alt", query))
                            .url(src.getStr("medium"))
                            .build());
                }
            }
        } catch (Exception e) {
            log.warn("Pexels 搜索失败 ({})", e.getClass().getSimpleName());
        }
        return imageList;
    }

    private List<ImageResource> searchOpenverse(String query) {
        List<ImageResource> images = new ArrayList<>();
        try (HttpResponse response = HttpRequest.get("https://api.openverse.org/v1/images/")
                .header("User-Agent", "ForgeDemo/1.0 (https://github.com/TCOAC/ai-code-forge)")
                .form("q", query).form("license", "cc0,pdm").form("page_size", 12)
                .timeout(12000).execute()) {
            if (!response.isOk()) {
                log.warn("Openverse HTTP {}", response.getStatus());
                return images;
            }
            JSONArray rows = JSONUtil.parseObj(response.body()).getJSONArray("results");
            for (int i = 0; i < rows.size(); i++) {
                JSONObject row = rows.getJSONObject(i);
                String license = row.getStr("license", "");
                String url = row.getStr("thumbnail", "");
                if (!("cc0".equals(license) || "pdm".equals(license))
                        || !url.startsWith("https://api.openverse.org/v1/images/")) continue;
                images.add(ImageResource.builder().category(ImageCategoryEnum.CONTENT)
                        .description(query + " (Openverse, " + license + ")").url(url).build());
            }
        } catch (Exception e) {
            log.warn("Openverse 搜索失败 ({})", e.getClass().getSimpleName());
        }
        return images;
    }
}
