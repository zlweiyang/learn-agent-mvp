package com.my.agent.core;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;
import com.my.agent.model.Message;
import com.my.agent.model.ToolCall;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.rmi.RemoteException;
import java.util.List;
import java.util.Map;

public class DashScopeClient {

    private static final Logger logger = LoggerFactory.getLogger(DashScopeClient.class);
    private static final String API_URL = "https://dashscope.aliyuncs.com/compatible-mode/v1/chat/completions";
    private final String apiKey;
    private final HttpClient httpClient;
    private final Gson gson;


    public DashScopeClient(String apiKey) {
        this.apiKey = apiKey;
        this.httpClient = HttpClient.newHttpClient();
        this.gson = new Gson();
    }

    public Message chat(List<Message> messages, List<Map<String, Object>> tools) throws IOException, InterruptedException {
        JsonObject requestBody = new JsonObject();
        requestBody.addProperty("model", "qwen-max");

        JsonArray msgsArray = new JsonArray();
        for (Message msg : messages) {
            JsonObject msgObj = new JsonObject();
            msgObj.addProperty("role", msg.getRole());
            if (msg.getContent() != null) {
                msgObj.addProperty("content", msg.getContent());
            }
            if (msg.getToolCalls() != null && !msg.getToolCalls().isEmpty()) {
                JsonArray tcArray = new JsonArray();
                for (ToolCall tc : msg.getToolCalls()) {
                    JsonObject tcObject = new JsonObject();
                    tcObject.addProperty("id", tc.getId());
                    tcObject.addProperty("type", tc.getType());
                    JsonObject funcObject = new JsonObject();
                    funcObject.addProperty("name", tc.getFunction().getName());
                    funcObject.addProperty("arguments", tc.getFunction().getArguments());
                    tcObject.add("function", funcObject);
                    tcArray.add(tcObject);
                }
                msgObj.add("tool_calls", tcArray);
            }
            if (msg.getToolCallId() != null) {
                msgObj.addProperty("tool_call_id", msg.getToolCallId());
            }
            msgsArray.add(msgObj);
        }
        requestBody.add("messages", msgsArray);

        if (tools != null && !tools.isEmpty()) {
            JsonArray toolsArray = new JsonArray();
            for (Map<String, Object> tool : tools) {
                JsonObject toolObject = new JsonObject();
                toolObject.addProperty("type", "function");
                JsonObject funcObj = new JsonObject();
                funcObj.addProperty("name", (String) tool.get("name"));
                funcObj.addProperty("description", (String) tool.get("description"));

                if (tool.containsKey("parameters")) {
                    funcObj.add("parameters", gson.toJsonTree(tool.get("parameters")));
                }else {
                    JsonObject emptyParams = new JsonObject();
                    emptyParams.addProperty("type", "object");
                    funcObj.add("parameters", emptyParams);
                }
                toolObject.add("function", funcObj);
                toolsArray.add(toolObject);
            }
            requestBody.add("tools", toolsArray);
        }

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(API_URL))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(requestBody.toString()))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        JsonObject jsonObject = gson.fromJson(response.body(), JsonObject.class);
        if (response.statusCode() != 200){
            throw new RemoteException("API Error: " + response.body());
        }


        Message result = new Message();
        if (jsonObject.has("choices")) {
            JsonObject choice = jsonObject.getAsJsonArray("choices").get(0).getAsJsonObject();
            String finishReason = choice.has("finish_reason") ? choice.get("finish_reason").getAsString() : "unknown";
            logger.debug("LLM Response Finish Reason: {}", finishReason);

            JsonObject messageObj = choice.getAsJsonObject("message");
            result.setRole(messageObj.get("role").getAsString());

            if (messageObj.has("content") && !messageObj.get("content").isJsonNull()) {
                String content = messageObj.get("content").getAsString();
                logger.debug("LLM Content Length: {} chars", content.length());
                result.setContent(content);
            }

            if (messageObj.has("tool_calls")){
                List<ToolCall> toolCalls = gson.fromJson(messageObj.get("tool_calls"), new TypeToken<List<ToolCall>>() {
                }.getType());
                result.setToolCalls(toolCalls);
            }
        } else {
            logger.warn("LLM Response missing choices array");
        }

        return result;
    }
}
