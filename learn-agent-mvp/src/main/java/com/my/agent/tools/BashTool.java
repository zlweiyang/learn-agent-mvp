package com.my.agent.tools;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Map;

public class BashTool implements Tool{
    @Override
    public String getName() {
        return "bash";
    }

    @Override
    public String getDescription() {
        return "在系统shell中执行命令。用于运行程序、管理进程、安装依赖等操作。";
    }

    @Override
    public Map<String, Object> getSchema() {
        return Map.of(
                "type","object",
                "properties", Map.of("type", "string", "description","要执行的bash命令"
                ),
                "required",new String[]{"command"}
        );
    }

    @Override
    public String execute(Map<String, Object> args) {
        String command = (String) args.get("command");
        if (command == null || command.isEmpty()){
            return "[error:命令为空]";
        }

        try{
            ProcessBuilder pb = new ProcessBuilder("/bin/bash", "-c", command);
            pb.redirectErrorStream(true);
            Process process = pb.start();

            StringBuilder output = new StringBuilder();
            try (BufferedReader bufferedReader = new BufferedReader(new InputStreamReader( process.getInputStream()))){
                String line;
                while ((line = bufferedReader.readLine()) != null){
                    output.append(line).append("\n");
                }

                int exitCode = process.waitFor();
                String result = output.toString();

                if (exitCode != 0){
                    result += "\n[exit code: " + exitCode + "]";
                }
                return result.isEmpty()? "(no output)" : result.trim();
            } catch (InterruptedException e) {
                throw new RuntimeException(e);
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
}
