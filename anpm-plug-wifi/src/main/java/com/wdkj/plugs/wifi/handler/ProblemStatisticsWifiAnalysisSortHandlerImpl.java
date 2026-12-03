package com.wdkj.plugs.wifi.handler;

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
public class ProblemStatisticsWifiAnalysisSortHandlerImpl extends AbstractWifiAnalysisSortHandler {

    @Override
    public WifiAnalysisSortFieldEnum getCode() {
        return WifiAnalysisSortFieldEnum.PROBLEM_STATISTICS;
    }

    @Override
    public Comparator ascComparator() {
        return new Comparator<WifiAnalysisVO>() {
            @Override
            public int compare(WifiAnalysisVO o1, WifiAnalysisVO o2) {
                Integer problemStatistics = o1.getProblemStatistics(), problemStatistics2 = o2.getProblemStatistics();
                if (Objects.isNull(problemStatistics) || Objects.isNull(problemStatistics2)) {
                    return 0;
                }
                return problemStatistics.compareTo(problemStatistics2);
            }
        };
    }

    @Override
    public Comparator descComparator() {
        return new Comparator<WifiAnalysisVO>() {
            @Override
            public int compare(WifiAnalysisVO o1, WifiAnalysisVO o2) {
                Integer problemStatistics = o1.getProblemStatistics(), problemStatistics2 = o2.getProblemStatistics();
                if (Objects.isNull(problemStatistics) || Objects.isNull(problemStatistics2)) {
                    return 0;
                }
                return problemStatistics2.compareTo(problemStatistics);
            }
        };
    }
}
