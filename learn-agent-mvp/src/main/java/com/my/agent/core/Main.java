package com.my.agent.core;


import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        String apiKey = System.getenv("DASHSCOPE_API_KEY");
        if (apiKey == null || apiKey.isEmpty()){
            System.err.println("请设置环境变量DASHSCOPE_API_KEY");
            System.exit(1);
        }

        String workspaceDir = System.getProperty("user.dir");
        DashScopeClient llmClient = new DashScopeClient(apiKey);
        AgentLoop agentLoop = new AgentLoop(llmClient, workspaceDir, "lead");

        System.out.println("My agent start, input 'exit' or 'quit' end");
        Scanner scanner = new Scanner(System.in);
        while (true){
            System.out.println("\n你:");
            String input = scanner.nextLine();
            if ("exit".equalsIgnoreCase(input) || "quit".equalsIgnoreCase(input)){
                break;
            }
            agentLoop.run(input);
        }

        scanner.close();

    }
}