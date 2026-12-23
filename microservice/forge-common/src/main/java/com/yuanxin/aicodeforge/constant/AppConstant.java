package com.yuanxin.aicodeforge.constant;

/**
 * 应用常量
 */
public interface AppConstant {
    // 同机运行时，应用服务、截图服务和静态站点使用同一个项目根目录。
    String WORKSPACE = System.getenv().getOrDefault("FORGE_WORKSPACE", System.getProperty("user.dir"));

    /**
     * 精选应用的优先级
     */
    Integer GOOD_APP_PRIORITY = 99;

    /**
     * 默认应用优先级
     */
    Integer DEFAULT_APP_PRIORITY = 0;

    /**
     * 应用生成目录
     */
    String CODE_OUTPUT_ROOT_DIR = WORKSPACE + "/tmp/code_output";

    /**
     * 应用部署目录
     */
    String CODE_DEPLOY_ROOT_DIR = WORKSPACE + "/tmp/code_deploy";

    /**
     * 应用部署域名
     */
    String CODE_DEPLOY_HOST = "http://localhost";
}