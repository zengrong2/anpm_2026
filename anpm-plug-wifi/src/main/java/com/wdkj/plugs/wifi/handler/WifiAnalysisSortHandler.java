package com.wdkj.plugs.wifi.handler;

import com.wdkj.plugs.utils.enu.wifi.WifiAnalysisSortFieldEnum;
import com.wdkj.plugs.wifi.dto.WifiAnalysisSortDTO;

import java.util.Comparator;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2022/9/1
 * 描述：
 */
public interface WifiAnalysisSortHandler {

    WifiAnalysisSortFieldEnum getCode();

    void doHandler(WifiAnalysisSortDTO dto);

    Comparator ascComparator();

    Comparator descComparator();

}
