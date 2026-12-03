package com.wdkj.plugs.wifi.handler;

import cn.hutool.core.date.DateTime;
import com.wdkj.plugs.utils.enu.wifi.WifiAnalysisSortFieldEnum;
import com.wdkj.plugs.wifi.vo.WifiAnalysisVO;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.Objects;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2022/9/1
 * 描述：
 */
@Service
public class StartTimeWifiAnalysisSortHandlerImpl extends AbstractWifiAnalysisSortHandler {

    @Override
    public WifiAnalysisSortFieldEnum getCode() {
        return WifiAnalysisSortFieldEnum.START_TIME;
    }

    @Override
    public Comparator ascComparator() {
        return new Comparator<WifiAnalysisVO>() {
            @Override
            public int compare(WifiAnalysisVO o1, WifiAnalysisVO o2) {
                DateTime startDate1 = cn.hutool.core.date.DateUtil.date(o1.getStartTime());
                DateTime startDate2 = cn.hutool.core.date.DateUtil.date(o2.getStartTime());
                if (Objects.isNull(startDate1) || Objects.isNull(startDate2)) {
                    return 0;
                }
                return startDate1.compareTo(startDate2);
            }
        };
    }

    @Override
    public Comparator descComparator() {
        return new Comparator<WifiAnalysisVO>() {
            @Override
            public int compare(WifiAnalysisVO o1, WifiAnalysisVO o2) {
                DateTime startDate1 = cn.hutool.core.date.DateUtil.date(o1.getStartTime());
                DateTime startDate2 = cn.hutool.core.date.DateUtil.date(o2.getStartTime());
                if (Objects.isNull(startDate1) || Objects.isNull(startDate2)) {
                    return 0;
                }
                return startDate2.compareTo(startDate1);
            }
        };
    }
}
