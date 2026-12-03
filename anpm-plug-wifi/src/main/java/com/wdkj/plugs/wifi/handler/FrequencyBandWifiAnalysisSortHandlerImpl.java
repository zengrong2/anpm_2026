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
public class FrequencyBandWifiAnalysisSortHandlerImpl extends AbstractWifiAnalysisSortHandler {

    @Override
    public WifiAnalysisSortFieldEnum getCode() {
        return WifiAnalysisSortFieldEnum.FREQUENCY_BAND;
    }

    @Override
    public Comparator ascComparator() {
        return new Comparator<WifiAnalysisVO>() {
            @Override
            public int compare(WifiAnalysisVO o1, WifiAnalysisVO o2) {
                String frequencyBand = o1.getFrequencyBand(), frequencyBand2 = o2.getFrequencyBand();
                if (Objects.isNull(frequencyBand) || Objects.isNull(frequencyBand2)) {
                    return 0;
                }
                return frequencyBand.compareTo(frequencyBand2);
            }
        };
    }

    @Override
    public Comparator descComparator() {
        return new Comparator<WifiAnalysisVO>() {
            @Override
            public int compare(WifiAnalysisVO o1, WifiAnalysisVO o2) {
                String frequencyBand = o1.getFrequencyBand(), frequencyBand2 = o2.getFrequencyBand();
                if (Objects.isNull(frequencyBand) || Objects.isNull(frequencyBand2)) {
                    return 0;
                }
                return frequencyBand2.compareTo(frequencyBand);
            }
        };
    }
}
