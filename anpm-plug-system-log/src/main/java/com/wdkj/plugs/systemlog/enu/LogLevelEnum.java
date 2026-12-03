package com.wdkj.plugs.systemlog.enu;


import com.wdkj.plugs.utils.enu.EnumTypeHandleUtils;

public enum LogLevelEnum {

	LEVEL1(1, "systemLog.Grade1"),
	LEVEL2(2, "systemLog.Level2"),
	LEVEL3(3, "systemLog.Level3"),
	LEVEL4(4, "systemLog.Level4"),
	LEVEL5(5, "systemLog.Level5"),
	LEVEL6(6, "systemLog.Level6"),
    ;

    private String lable;
    private int code;

    private LogLevelEnum(int code, String lable)
    {
        this.lable = lable;
        this.code = code;
    }

    public static String lable(int value)
    {
        for (LogLevelEnum c : LogLevelEnum.values())
        {
            if (c.code()==value)
            {
                return EnumTypeHandleUtils.getMessage(c.lable);
            }
        }
        return null;
    }

    public static int code(String lable)
    {
        for (LogLevelEnum c : LogLevelEnum.values())
        {
            if (c.lable().equals(lable))
            {
                return c.code;
            }
        }
        return 0;
    }

    public String lable()
    {
        return EnumTypeHandleUtils.getMessage(lable);
    }

    public int code()
    {
        return code;
    }
}
