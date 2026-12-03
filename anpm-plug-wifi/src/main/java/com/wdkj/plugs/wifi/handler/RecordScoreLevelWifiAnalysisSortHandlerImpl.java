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
public class RecordScoreLevelWifiAnalysisSortHandlerImpl extends AbstractWifiAnalysisSortHandler {

    @Override
    public WifiAnalysisSortFieldEnum getCode() {
        return WifiAnalysisSortFieldEnum.RECORD_SCORE_LEVEL;
    }

    @Override
    public Comparator ascComparator() {
        return new Comparator<WifiAnalysisVO>() {
            @Override
            public int compare(WifiAnalysisVO o1, WifiAnalysisVO o2) {
                BigDecimal recordScoreLevel = o1.getRecordScore(), recordScoreLevel2 = o2.getRecordScore();
                if (Objects.isNull(recordScoreLevel) || Objects.isNull(recordScoreLevel2)) {
                    return 0;
                }
                return recordScoreLevel.compareTo(recordScoreLevel2);
            }
        };
    }

    @Override
    public Comparator descComparator() {
        return new Comparator<WifiAnalysisVO>() {
            @Override
            public int compare(WifiAnalysisVO o1, WifiAnalysisVO o2) {
                BigDecimal recordScoreLevel = o1.getRecordScore(), recordScoreLevel2 = o2.getRecordScore();
                if (Objects.isNull(recordScoreLevel) || Objects.isNull(recordScoreLevel2)) {
                    return 0;
                }
                return recordScoreLevel2.compareTo(recordScoreLevel);
            }
        };
    }
}
