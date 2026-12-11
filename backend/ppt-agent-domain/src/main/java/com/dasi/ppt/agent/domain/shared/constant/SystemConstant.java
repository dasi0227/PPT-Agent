package com.dasi.ppt.agent.domain.shared.constant;

@SuppressWarnings("unused")
public class SystemConstant {

    private static final String OS_NAME = System.getProperty("os.name");
    public static final boolean IS_MAC = OS_NAME.startsWith("Mac");
    public static final boolean IS_WINDOWS = OS_NAME.startsWith("Windows");

    public static final String PROJECT_FILE = "\\.(?:meta|constraint|outline)\\.json|(sli_[A-Za-z0-9_-]+)\\.(?:json|html)";
}
