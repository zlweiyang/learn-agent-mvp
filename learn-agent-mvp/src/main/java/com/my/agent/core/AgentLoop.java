package com.my.agent.core;

import com.google.gson.Gson;
import com.my.agent.model.Message;
import com.my.agent.tools.BashTool;
import com.my.agent.tools.Tool;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.*;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AgentLoop {

    private static final Logger logger = LoggerFactory.getLogger(AgentLoop.class);
    private final DashScopeClient llmClient;
    private final List<Message> messages;
    private Map<String, Tool> tools;

    private boolean running = true;
    private final Gson gson = new Gson();

    public AgentLoop(DashScopeClient llmClient, String workspaceDir, String role) {
        this.llmClient = llmClient;
        this.messages = new ArrayList<>();
        this.tools = new HashMap<>();

        // bash工具
        registerTool(new BashTool());
    }

    public void run(String initialPrompt) {
        messages.add(new Message("user", initialPrompt));

        while (running) {
//            long loopStart = System.currentTimeMillis();
            try {
//                long llmStart = System.currentTimeMillis();
                Message responseMsg = llmClient.chat(messages, getToolSchemas());

                messages.add(responseMsg);

                String responseContent = responseMsg.getContent();
                if (responseContent == null) {
                    responseContent = "";
                }
                // 解析工具
                List<Map<String, Object>> toolCalls = parseToolCalls(responseMsg);

                if (!responseContent.isEmpty()) {
                    System.out.println("Agent: " + responseContent);
                }
                if (toolCalls.isEmpty()) {
                    break;
                }
                for (Map<String, Object> call : toolCalls){
                    String toolName = (String) call.get("name");
                    Map<String,Object> args = (Map<String, Object>)call.get("arguments");

                    logger.info("Executing tool:{} with args:{}", toolName, gson.toJson(args));

                    String output = executeTool(toolName, args);

                    Message toolMsg = new Message("tool", output);
                    toolMsg.setToolCallId((String) call.get("id"));
                    messages.add(toolMsg);
                }
            } catch (Exception e) {
                logger.error("Agent loop error, e");
                String errorMsg = "系统错误:" + e.getMessage();
                messages.add(new Message("assistant", errorMsg));
                System.err.println(errorMsg);
                e.printStackTrace();
            }
        }
    }

    private String executeTool(String toolName, Map<String, Object> args){
        Tool tool = tools.get(toolName);
        if (tool == null){
            return "[error:未知工具" + toolName + "]";
        }
        try{
            String result = tool.execute(args);
            return result;
        }catch (Exception e){
            return "[error: " + e.getMessage() + "]";
        }
    }

    private List<Map<String, Object>> parseToolCalls(Message responseMsg) {
        List<Map<String, Object>> calls = new ArrayList<>();
        if (responseMsg.getToolCalls() != null) {
            for (var tc : responseMsg.getToolCalls()) {
                Map<String, Object> call = new HashMap<>();
                call.put("id", tc.getId());
                call.put("name", tc.getFunction().getName());


                String argsStr = tc.getFunction().getArguments();
                Map<String, Object> argsMap = new HashMap<>();
                if (argsStr != null && !argsStr.isEmpty()) {
                    try {
                        Map<String, Object> parsed = gson.fromJson(argsStr, Map.class);
                        if (parsed != null) {
                            argsMap = parsed;
                        }
                    } catch (Exception e) {
                        logger.warn("Failed to parse tool arguments for {}: {}", tc.getFunction().getName(), argsStr);
                        argsMap.put("_raw_args", call);
                    }
                }
                call.put("arguments", argsMap);
                calls.add(call);
            }
        }
        return calls;
    }

    private List<Map<String, Object>> getToolSchemas() {
        List<Map<String, Object>> schemas = new ArrayList<>();
        for (Tool tool : tools.values()) {
            Map<String, Object> schema = tool.getSchema();
            Map<String, Object> fullSchema = new HashMap<>(schema);
            fullSchema.put("name", tool.getName());
            fullSchema.put("description", tool.getDescription());
            schemas.add(fullSchema);
        }
        return schemas;
    }

    private void registerTool(Tool tool){
        tools.put(tool.getName(), tool);
    }
}
