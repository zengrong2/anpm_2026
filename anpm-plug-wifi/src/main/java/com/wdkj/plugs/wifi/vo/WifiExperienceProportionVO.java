package com.wdkj.plugs.wifi.vo;




import java.util.List;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2022/8/15
 * 描述：
 */

public class WifiExperienceProportionVO {


    private List<PieChartData> chartData;


    public List<PieChartData> getChartData() {
        return chartData;
    }

    public void setChartData(List<PieChartData> chartData) {
        this.chartData = chartData;
    }

    public static class PieChartData {

        private final Object value;
        private final String label;

        public PieChartData(Object value, String label) {
            this.value = value;
            this.label = label;
        }

        public Object getValue() {
            return value;
        }

        public String getLabel() {
            return label;
        }
    }

    @Override
    public String toString() {
        return "WifiExperienceProportionVO{" +
                "chartData=" + chartData +
                '}';
    }
}
