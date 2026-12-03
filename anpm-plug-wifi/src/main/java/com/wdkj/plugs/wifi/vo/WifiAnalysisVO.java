package com.wdkj.plugs.wifi.vo;



import java.math.BigDecimal;
import java.util.Date;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2022/8/15
 * 描述：
 */

public class WifiAnalysisVO {

    /**
     * 主键
     */

    private Integer id;

    /**
     * 组织ID
     */

    private Integer orgId;

    /**
     * 组织ID
     */

    private String orgName;


    /**
     * 特征，多个用逗号分割
     */
    private String pointName;

    /**
     * 协议
     */
    private String deal;

    /**
     * 房间号
     */
    private String roomNum;

    /**
     * 是否存在图片（0-没有，1存在）
     */
    private Integer hasImageState;

    /**
     * ssid
     */

    private String ssid;

    /**
     * 频段
     */

    private String frequencyBand;

    /**
     * 频宽
     */

    private Integer band;

    /**
     * 信号强度
     */

    private Integer dbm;

    /**
     * 协商连接速率
     */

    private BigDecimal linkSpeed;

    /**
     * 外网下载速率
     */

    private BigDecimal downAvgSpeed;

    /**
     * 外网上行速率
     */

    private BigDecimal upAvgSpeed;

    /**
     * 内网下载速率
     */

    private BigDecimal intranetDownAvgSpeed;

    /**
     * 内网上行速率
     */

    private BigDecimal intranetUpAvgSpeed;

    /**
     * 网关响应
     */

    private BigDecimal latency;

    /**
     * 测试开始时间
     */

    private Long startTime;

    /**
     * 测试结束时间
     */

    private Long endTime;

    /**
     * 测试结束时间
     */

    private String dateTime;

    /**
     * 问题项统计
     */

    private Integer problemStatistics;

    private String uuid;

    /**
     * 数据上报时间，创建时间
     */

    private String createTime;

    /**
     * 数据上报时间，创建时间
     */

    private Date createDate;


    private BigDecimal recordScore;



    private String recordScoreLevel;

    public BigDecimal getIntranetDownAvgSpeed() {
        return intranetDownAvgSpeed;
    }

    public void setIntranetDownAvgSpeed(BigDecimal intranetDownAvgSpeed) {
        this.intranetDownAvgSpeed = intranetDownAvgSpeed;
    }

    public BigDecimal getIntranetUpAvgSpeed() {
        return intranetUpAvgSpeed;
    }

    public void setIntranetUpAvgSpeed(BigDecimal intranetUpAvgSpeed) {
        this.intranetUpAvgSpeed = intranetUpAvgSpeed;
    }

    public String getRecordScoreLevel() {
        return recordScoreLevel;
    }

    public void setRecordScoreLevel(String recordScoreLevel) {
        this.recordScoreLevel = recordScoreLevel;
    }

    public BigDecimal getRecordScore() {
        return recordScore;
    }

    public void setRecordScore(BigDecimal recordScore) {
        this.recordScore = recordScore;
    }

    public WifiAnalysisVO() {
        this.hasImageState = 0;
        this.problemStatistics = 0;
    }

    public Date getCreateDate() {
        return createDate;
    }

    public void setCreateDate(Date createDate) {
        this.createDate = createDate;
    }

    public String getCreateTime() {
        return createTime;
    }

    public void setCreateTime(String createTime) {
        this.createTime = createTime;
    }

    public String getUuid() {
        return uuid;
    }

    public void setUuid(String uuid) {
        this.uuid = uuid;
    }

    public String getDeal() {
        return deal;
    }

    public void setDeal(String deal) {
        this.deal = deal;
    }

    public String getDateTime() {
        return dateTime;
    }

    public void setDateTime(String dateTime) {
        this.dateTime = dateTime;
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public Integer getOrgId() {
        return orgId;
    }

    public void setOrgId(Integer orgId) {
        this.orgId = orgId;
    }

    public String getOrgName() {
        return orgName;
    }

    public void setOrgName(String orgName) {
        this.orgName = orgName;
    }

    public String getPointName() {
        return pointName;
    }

    public void setPointName(String pointName) {
        this.pointName = pointName;
    }

    public String getRoomNum() {
        return roomNum;
    }

    public void setRoomNum(String roomNum) {
        this.roomNum = roomNum;
    }

    public Integer getHasImageState() {
        return hasImageState;
    }

    public void setHasImageState(Integer hasImageState) {
        this.hasImageState = hasImageState;
    }

    public String getSsid() {
        return ssid;
    }

    public void setSsid(String ssid) {
        this.ssid = ssid;
    }

    public String getFrequencyBand() {
        return frequencyBand;
    }

    public void setFrequencyBand(String frequencyBand) {
        this.frequencyBand = frequencyBand;
    }

    public Integer getBand() {
        return band;
    }

    public void setBand(Integer band) {
        this.band = band;
    }

    public Integer getDbm() {
        return dbm;
    }

    public void setDbm(Integer dbm) {
        this.dbm = dbm;
    }

    public BigDecimal getLinkSpeed() {
        return linkSpeed;
    }

    public void setLinkSpeed(BigDecimal linkSpeed) {
        this.linkSpeed = linkSpeed;
    }

    public BigDecimal getDownAvgSpeed() {
        return downAvgSpeed;
    }

    public void setDownAvgSpeed(BigDecimal downAvgSpeed) {
        this.downAvgSpeed = downAvgSpeed;
    }

    public BigDecimal getUpAvgSpeed() {
        return upAvgSpeed;
    }

    public void setUpAvgSpeed(BigDecimal upAvgSpeed) {
        this.upAvgSpeed = upAvgSpeed;
    }

    public BigDecimal getLatency() {
        return latency;
    }

    public void setLatency(BigDecimal latency) {
        this.latency = latency;
    }

    public Long getStartTime() {
        return startTime;
    }

    public void setStartTime(Long startTime) {
        this.startTime = startTime;
    }

    public Long getEndTime() {
        return endTime;
    }

    public void setEndTime(Long endTime) {
        this.endTime = endTime;
    }

    public Integer getProblemStatistics() {
        return problemStatistics;
    }

    public void setProblemStatistics(Integer problemStatistics) {
        this.problemStatistics = problemStatistics;
    }

    @Override
    public String toString() {
        return "WifiAnalysisVO{" +
                "id=" + id +
                ", orgId=" + orgId +
                ", orgName='" + orgName + '\'' +
                ", pointName='" + pointName + '\'' +
                ", deal='" + deal + '\'' +
                ", roomNum='" + roomNum + '\'' +
                ", hasImageState=" + hasImageState +
                ", ssid='" + ssid + '\'' +
                ", frequencyBand='" + frequencyBand + '\'' +
                ", band=" + band +
                ", dbm=" + dbm +
                ", linkSpeed=" + linkSpeed +
                ", downAvgSpeed=" + downAvgSpeed +
                ", upAvgSpeed=" + upAvgSpeed +
                ", latency=" + latency +
                ", startTime=" + startTime +
                ", endTime=" + endTime +
                ", dateTime='" + dateTime + '\'' +
                ", problemStatistics=" + problemStatistics +
                ", uuid='" + uuid + '\'' +
                ", createTime='" + createTime + '\'' +
                ", createDate=" + createDate +
                ", recordScore=" + recordScore +
                ", recordScoreLevel='" + recordScoreLevel + '\'' +
                '}';
    }
}
