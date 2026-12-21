package com.liwu.aillm.eval;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * 加载 classpath 下的 golden-set.json。
 *
 * <p>手读 JsonNode 而不用 record 反序列化：Jackson 版本间对 record / 缺失字段的
 * 处理有差异，手动读取对缺失字段天然宽容（评测集后续加字段不会崩）。</p>
 *
 * @author liwu
 */
public final class GoldenSetLoader {

    private static final String RESOURCE = "golden-set.json";

    private GoldenSetLoader() {
    }

    public static List<GoldenCase> load() {
        try (InputStream in = GoldenSetLoader.class.getClassLoader().getResourceAsStream(RESOURCE)) {
            if (in == null) {
                throw new IllegalStateException("找不到评测集资源: " + RESOURCE);
            }
            JsonNode root = new ObjectMapper().readTree(in);
            List<GoldenCase> cases = new ArrayList<>();
            for (JsonNode node : root.path("cases")) {
                List<String> keyPoints = new ArrayList<>();
                node.path("keyPoints").forEach(k -> keyPoints.add(k.asText()));
                cases.add(new GoldenCase(
                        text(node, "id"),
                        text(node, "category"),
                        text(node, "question"),
                        text(node, "expectedSource"),
                        text(node, "expectedTool"),
                        keyPoints,
                        text(node, "note")
                ));
            }
            return cases;
        } catch (Exception e) {
            throw new IllegalStateException("加载评测集失败", e);
        }
    }

    private static String text(JsonNode node, String field) {
        JsonNode v = node.get(field);
        return v == null || v.isNull() ? null : v.asText();
    }
}
