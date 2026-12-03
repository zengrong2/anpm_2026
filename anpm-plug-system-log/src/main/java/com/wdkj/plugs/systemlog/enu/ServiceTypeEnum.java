package com.wdkj.plugs.systemlog.enu;


import com.wdkj.plugs.utils.enu.EnumTypeHandleUtils;

public enum ServiceTypeEnum {

	PLUG_SERVER(1, "anpm-plug-server"),
	SNMP_ANALYSE(2, "anpm-snmpdata-analyse"),
	EXTRACT(3, "anpm-plug-extract"),
	REPORT(4, "anpm-report-server"),
	MESSAGE(5, "anpm-plug-message-server"),
	AUTO_DISCOVER(6, "anpm-terminal-analysis"),
    ;

    private String lable;
    private int code;

    private ServiceTypeEnum(int code, String lable)
    {
        this.lable = lable;
        this.code = code;
    }

    public static String lable(int value)
    {
        for (ServiceTypeEnum c : ServiceTypeEnum.values())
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
        for (ServiceTypeEnum c : ServiceTypeEnum.values())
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
