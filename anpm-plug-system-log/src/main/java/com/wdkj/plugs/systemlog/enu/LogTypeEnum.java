package com.wdkj.plugs.systemlog.enu;

import com.wdkj.plugs.utils.enu.EnumTypeHandleUtils;

public enum LogTypeEnum
{
	LOG_TYPE_OPT(1, "systemLog.OperationLog"), LOG_TYPE_LOGIN_SUCCESS(2, "systemLog.loginSuccessful"), LOG_TYPE_LOGIN_FAIL(3, "systemLog.LoginFailed")
	, LOG_TYPE_ERROR(4, "error"), LOG_TYPE_INFO(5, "info");

	private String lable;
	private int code;

	private LogTypeEnum(int code, String lable)
	{
		this.lable = lable;
		this.code = code;
	}

	public static String lable(int value)
	{
		for (LogTypeEnum c : LogTypeEnum.values())
		{
			if (c.code() == value)
			{
				return EnumTypeHandleUtils.getMessage(c.lable);
			}
		}
		return null;
	}

	public static int code(String lable)
	{
		for (LogTypeEnum c : LogTypeEnum.values())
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
