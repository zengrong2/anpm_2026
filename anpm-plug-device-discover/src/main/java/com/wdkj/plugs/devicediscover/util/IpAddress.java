package com.wdkj.plugs.devicediscover.util;

import com.wdkj.plugs.utils.ip.IpVerify;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class IpAddress {
    public static boolean isIp(String addr)
    {
        /**
         * 判断IP格式和范围
         */
//        String rexp = "([1-9]|[1-9]\\d|1\\d{2}|2[0-4]\\d|25[0-5])(\\.(\\d|[1-9]\\d|1\\d{2}|2[0-4]\\d|25[0-5])){3}";
//        Pattern pat = Pattern.compile(rexp);
//        Matcher mat = pat.matcher(addr);
//        boolean ipAddress = mat.find();
//        return ipAddress;
        return IpVerify.verifyIPv4OrIPv6(addr);
    }
}
