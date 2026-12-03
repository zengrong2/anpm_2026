package com.wdkj.plugs.devicediscover.util;

import com.wdkj.plugs.utils.ip.IpVerify;

public class IpUtil {

    /**
     * 判断两个IP段是否相交
     *
     * @param ipRange1 IP段1   数据格式   xxx.xxx.xxx.xxx-xxx.xxx.xxx.xxx
     * @param ipRange2 IP段2    数据格式   xxx.xxx.xxx.xxx-xxx.xxx.xxx.xxx
     * @return 是否相交
     */
    public static boolean ipRange1IntersectIpRange2(String ipRange1, String ipRange2) {
        String beginIp1 = ipRange1.split("-")[0];
        String endIp1 = ipRange1.split("-")[1];

        String beginIp2 = ipRange2.split("-")[0];
        String endIp2 = ipRange2.split("-")[1];

        return getIp2Long(endIp1) >= getIp2Long(beginIp2) && getIp2Long(endIp2) >= getIp2Long(beginIp1);
    }

    /**
     * 将IP转换为Long类型
     *
     * @param ip 待转换的IP
     * @return 转换为Long后的值
     */
    public static long getIp2Long(String ip) {
        // 去除空格
        ip = ip.trim();
        String separation = "\\.";
        boolean ipv6State = false;
        if (IpVerify.verifyIPv6(ip)) {
            separation = ":";
            ip = IpVerify.getFullIPv6(ip);
            ipv6State = true;
        }
        long ip2Long = 0L;

        // 如果是 IPv6 就吧Ip端转成 16 进制，在进行比较
        String[] ipSplits = ip.split(separation);
        for (String ipSplit : ipSplits) {
            ip2Long = ip2Long << 8 | (ipv6State ? Integer.parseInt(ipSplit, 16) : Integer.parseInt(ipSplit));
        }

        return ip2Long;
    }

    public static void main(String[] args) {
        String ipRange1 = "192.168.166.219-192.168.166.216";
        String ipRange2 = "192.168.166.100-192.168.166.214";

        System.out.println("==> ipRange1IntersectIpRange2: " + ipRange1IntersectIpRange2(ipRange1, ipRange2));
    }
}

