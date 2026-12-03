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
public class RecordScoreWifiAnalysisSortHandlerImpl extends AbstractWifiAnalysisSortHandler {

    @Override
    public WifiAnalysisSortFieldEnum getCode() {
        return WifiAnalysisSortFieldEnum.RECORD_SCORE;
    }

    @Override
    public Comparator ascComparator() {
        return new Comparator<WifiAnalysisVO>() {
            @Override
            public int compare(WifiAnalysisVO o1, WifiAnalysisVO o2) {
                BigDecimal recordScore = o1.getRecordScore(), recordScore2 = o2.getRecordScore();
                if (Objects.isNull(recordScore) || Objects.isNull(recordScore2)) {
                    return 0;
                }
                return recordScore.compareTo(recordScore2);
            }
        };
    }

    @Override
    public Comparator descComparator() {
        return new Comparator<WifiAnalysisVO>() {
            @Override
            public int compare(WifiAnalysisVO o1, WifiAnalysisVO o2) {
                BigDecimal recordScore = o1.getRecordScore(), recordScore2 = o2.getRecordScore();
                if (Objects.isNull(recordScore) || Objects.isNull(recordScore2)) {
                    return 0;
                }
                return recordScore2.compareTo(recordScore);
            }
        };
    }
}
