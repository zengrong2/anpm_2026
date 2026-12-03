package com.wdkj.plugs.inspection.entrty;

import java.util.LinkedHashMap;

/**
 * @author wangzx
 * @date 2025/3/6 14:27
 * @desciption:
 */
public class PlatformSystemRet {

    private LinkedHashMap<String,StateMsg> main;

    private LinkedHashMap<String,LinkedHashMap<String,StateMsg>> sub;


    public LinkedHashMap<String, StateMsg> getMain() {
        return main;
    }

    public void setMain(LinkedHashMap<String, StateMsg> main) {
        this.main = main;
    }

    public LinkedHashMap<String, LinkedHashMap<String, StateMsg>> getSub() {
        return sub;
    }

    public void setSub(LinkedHashMap<String, LinkedHashMap<String, StateMsg>> sub) {
        this.sub = sub;
    }
}
