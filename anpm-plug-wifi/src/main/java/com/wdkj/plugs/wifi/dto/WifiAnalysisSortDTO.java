package com.wdkj.plugs.wifi.dto;

import com.wdkj.plugs.wifi.vo.WifiAnalysisVO;

import java.util.List;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2022/9/1
 * 描述：
 */
public final class WifiAnalysisSortDTO {

    private Integer field;
    private Integer sort;
    private List<WifiAnalysisVO> datas;

    public Integer getField() {
        return field;
    }

    public void setField(Integer field) {
        this.field = field;
    }

    public Integer getSort() {
        return sort;
    }

    public void setSort(Integer sort) {
        this.sort = sort;
    }

    public List<WifiAnalysisVO> getDatas() {
        return datas;
    }

    public void setDatas(List<WifiAnalysisVO> datas) {
        this.datas = datas;
    }

    @Override
    public String toString() {
        return "WifiAnalysisSortDTO{" +
                "field=" + field +
                ", sort=" + sort +
                ", datas=" + datas +
                '}';
    }
}
