package com.rofast.boot.modddels.embed;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.rofast.boot.common.anno.Comment;
import com.rofast.boot.common.anno.ValueObject;
import com.rofast.boot.core.valueobject.ValueObjectModddel;
import com.rofast.boot.modddels.embed.interfaze.EmbeddingModel;
import com.rofast.boot.tools.SpringUtils;
import com.rofast.boot.tools.Tools;
import lombok.*;
import lombok.extern.log4j.Log4j2;
import org.springframework.http.*;
import org.springframework.web.client.RestTemplate;

@Log4j2
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
@ValueObject(code = "openai-embedding", name = "OpenAI兼容嵌入模型")
@Comment("OpenAI兼容协议的嵌入模型实现，适用于OpenAI、DeepSeek、豆包、通义千问等")
public class OpenAiEmbeddingModel extends ValueObjectModddel<OpenAiEmbeddingModel> implements EmbeddingModel {

    private static final String CONFIG_PREFIX = "modddels.embed.";

    private static String apiKey;
    private static String baseUrl;
    private static String model;
    private static int dimension;

    @Override
    public void runAfterRegister() {
        apiKey = SpringUtils.getProperty(CONFIG_PREFIX + "api-key");
        baseUrl = SpringUtils.getProperty(CONFIG_PREFIX + "base-url");
        model = SpringUtils.getProperty(CONFIG_PREFIX + "model");
        String dimensionStr = SpringUtils.getProperty(CONFIG_PREFIX + "dimension");
        if (Tools.anyEmpty(apiKey, baseUrl, model)) {
            throw new IllegalStateException("嵌入模型配置缺失，请在application.yml中配置 "
                    + CONFIG_PREFIX + "api-key / base-url / model");
        }
        if (Tools.isEmpty(dimensionStr)) {
            throw new IllegalStateException("嵌入模型维度缺失，请在application.yml中配置 "
                    + CONFIG_PREFIX + "dimension");
        }
        dimension = Integer.parseInt(dimensionStr.trim());
        log.info("[嵌入模型] 配置加载完成, baseUrl={}, model={}, dimension={}", baseUrl, model, dimension);
    }

    @Override
    public String encode(String text) {
        JSONObject body = new JSONObject();
        body.put("model", model);
        body.put("input", text);

        RestTemplate restTemplate = new RestTemplate();
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(apiKey);

        HttpEntity<String> entity = new HttpEntity<>(body.toJSONString(), headers);
        String url = baseUrl.replaceAll("/+$", "") + "/embeddings";

        try {
            ResponseEntity<String> response = restTemplate.exchange(url, HttpMethod.POST, entity, String.class);
            return parseEmbedding(response.getBody());
        } catch (Exception e) {
            log.error("嵌入模型调用失败: {}", e.getMessage(), e);
            throw new RuntimeException("嵌入模型调用失败: " + e.getMessage(), e);
        }
    }

    @Override
    public int dimension() {
        return dimension;
    }

    private String parseEmbedding(String responseJson) {
        JSONObject json = JSON.parseObject(responseJson);
        JSONArray data = json.getJSONArray("data");
        if (data == null || data.isEmpty()) {
            throw new RuntimeException("嵌入模型响应无data: " + responseJson);
        }
        JSONArray embedding = data.getJSONObject(0).getJSONArray("embedding");
        return embedding.toJSONString();
    }
}
