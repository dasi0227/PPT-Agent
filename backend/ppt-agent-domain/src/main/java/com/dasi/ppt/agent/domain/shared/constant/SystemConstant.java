package com.dasi.ppt.agent.domain.shared.constant;

import java.time.Duration;

@SuppressWarnings("unused")
public class SystemConstant {

    private static final String OS_NAME = System.getProperty("os.name");
    public static final boolean IS_MAC = OS_NAME.startsWith("Mac");
    public static final boolean IS_WINDOWS = OS_NAME.startsWith("Windows");
    public static final String APPLICATION_SUFFIX = IS_WINDOWS ? ".exe" : ".app";

    public static final String PROJECT_FILE = "\\.(?:meta|constraint|outline)\\.json|(sli_[A-Za-z0-9_-]+)\\.(?:json|html)";
    public static final String META_FILE = ".meta.json";
    public static final String CONSTRAINT_FILE = ".constraint.json";
    public static final String OUTLINE_FILE = ".outline.json";

    public static final String SPEC_SUFFIX = ".json";
    public static final String HTML_SUFFIX = ".html";
    public static final String ATTACHMENT_SUFFIX = ".png";
    public static final String SCREENSHOT_SUFFIX = ".png";
    public static final String THUMBNAIL_SUFFIX = ".webp";

    public static final String DECK_SCHEMA_PATH_FORMAT = "deck/%s.json";
    public static final String TOOL_DEFINITION_PATH_FORMAT = "tools/%s.json";

    private static final String RUNTIME_DIR = ".runtime/";
    public static final String ATTACHMENT_DIR = RUNTIME_DIR + "attachments/";
    public static final String SCREENSHOT_DIR = RUNTIME_DIR + "screenshots/";
    public static final String THUMBNAIL_DIR = RUNTIME_DIR + "thumbnails/";

    public static final String SYSTEM_OPEN = "system";
    public static final String INHERIT_OPEN = "inherit";

    public static final String NEW_NODE_ID = "new";

    public static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(80);
}
