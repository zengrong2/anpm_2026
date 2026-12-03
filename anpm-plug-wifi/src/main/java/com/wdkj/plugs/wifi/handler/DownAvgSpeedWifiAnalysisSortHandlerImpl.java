package com.wdkj.plugs.wifi.handler;

import com.wdkj.plugs.utils.enu.wifi.WifiAnalysisSortFieldEnum;
import com.wdkj.plugs.wifi.vo.WifiAnalysisVO;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.Objects;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2022/9/1
 * 描述：
 */
@Service
public class DownAvgSpeedWifiAnalysisSortHandlerImpl extends AbstractWifiAnalysisSortHandler {

    @Override
    public WifiAnalysisSortFieldEnum getCode() {
        return WifiAnalysisSortFieldEnum.DOWN_AVG_SPEED;
    }

    @Override
    public Comparator ascComparator() {
        return new Comparator<WifiAnalysisVO>() {
            @Override
            public int compare(WifiAnalysisVO o1, WifiAnalysisVO o2) {
                BigDecimal downAvgSpeed = o1.getDownAvgSpeed(), downAvgSpeed2 = o2.getDownAvgSpeed();
                if (Objects.isNull(downAvgSpeed) || Objects.isNull(downAvgSpeed2)) {
                    return 0;
                }
                return downAvgSpeed.compareTo(downAvgSpeed2);
            }
        };
    }

    @Override
    public Comparator descComparator() {
        return new Comparator<WifiAnalysisVO>() {
            @Override
            public int compare(WifiAnalysisVO o1, WifiAnalysisVO o2) {
                BigDecimal downAvgSpeed = o1.getDownAvgSpeed(), downAvgSpeed2 = o2.getDownAvgSpeed();
                if (Objects.isNull(downAvgSpeed) || Objects.isNull(downAvgSpeed2)) {
                    return 0;
                }
                return downAvgSpeed2.compareTo(downAvgSpeed);
            }
        };
    }
}
