package com.wdkj.plugs.reachability.web;

import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.bo.MyPage;
import com.wdkj.plugs.core.model.po.LogContent;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.exception.ServiceException;
import com.wdkj.plugs.groups.ValidationOrder;
import com.wdkj.plugs.model.bo.ReachableQuery;
import com.wdkj.plugs.model.po.DialTestData;
import com.wdkj.plugs.model.to.DialTestResult;
import com.wdkj.plugs.model.to.ReachableData;
import com.wdkj.plugs.model.to.ReachableDialTargetInfo;
import com.wdkj.plugs.model.vo.VReachableData;
import com.wdkj.plugs.reachability.service.IReachabilityService;
import com.wdkj.plugs.utils.cache.CacheUtil;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.excel.ExcelUtils;
import com.wdkj.plugs.utils.ip.IPPoolUtil;
import com.wdkj.plugs.utils.ip.IpVerify;
import com.wdkj.plugs.utils.json.JsonUtils;




import org.apache.commons.lang3.StringUtils;
import org.apache.poi.hssf.usermodel.HSSFCellStyle;
import org.apache.poi.hssf.util.HSSFColor;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.util.CollectionUtils;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.multipart.MultipartFile;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigInteger;
import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;


/**
 * @ClassName ArriveVerifyController
 * @Description TODO
 * @Author Mr.xie
 * @Date 2021/5/18 15:10
 */
@RestController
@RequestMapping("/reachable")

public class ReachabilityController extends MController {
    @Autowired
    private LocaleMessage localeMessage;

    private static Logger log = LoggerFactory.getLogger(ReachabilityController.class);
    @Autowired
    private RestTemplate restTemplate;

    @Value("${spring.kafka.topic.sendDialName:sendDialTopic}")
    private String topic;
    @Value("${anpm.service.testserverip:https://127.0.0.1:2021}")
    private String testserverip;

    @Autowired
    IReachabilityService reachabilityService;

    private final static String regex = "^([2-9][0-9]|[1-9]\\d{2,3}|[1-5]\\d{4}|6[0]{4})$";

    @PostMapping("/executeValidate")
//    
    
    public Result<?> executeValidate(HttpServletRequest request, @Validated({ValidationOrder.class}) ReachableQuery reachableQuery, MultipartFile files) throws ServiceException {

        try {
            User user = Context.getCurrentUser(request);

            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.NO_PERMISSIONS);
            }

            //数据校验
            Result<?> vliatedData = vliatedData(reachableQuery);
            if (vliatedData.getCode() != MessageEnum.SUCCESS.code()) {
                return vliatedData;
            }

            try {
                Thread.sleep(500);
            } catch (InterruptedException e1) {

            }
            String tokenId = request.getHeader("tokenId");//用户标志
            ReachableData data = new ReachableData();
            String targetIps = reachableQuery.getTargetIps();
            Integer dialType = reachableQuery.getDialType();
            String probeIp = reachableQuery.getProbeIp();
            String code = reachableQuery.getCode();

            data.setTokenId(tokenId);
            data.setProbeIp(probeIp);
            data.setDialType(dialType);
            data.setServeType(2);
            data.setCode(code);
//            执行方式=1  手动导入
            if (reachableQuery.getChoiceMode() == 1) {
                if (StringUtils.isEmpty(targetIps)) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("reachability.PETTIS"));
                }
                String[] ips = targetIps.split("-");
                if (!checkTargetIp(ips)) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("reachability.PETCTIS"));
                }
                if (ips.length == 1) {
                    targetIps = targetIps + "-" + targetIps;
                } else if (!clickIps(targetIps) || ips.length > FIGURE_2) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("reachability.PETCTIS"));
                }

                String ports = reachableQuery.getPorts();

                boolean b = dialType == null;
                if (b) {
                    return new Result<>(MessageEnum.PARAM_CLASS_ERROR);
                }
                if (StringUtils.isAllBlank(probeIp)) {
                    return new Result<>(MessageEnum.PARAMETER_ERROR);
                }
                if (StringUtils.isBlank(ports)) {
                    return new Result<>(MessageEnum.PARAMETER_ERROR);
                }

                ReachableDialTargetInfo info = new ReachableDialTargetInfo();
                info.setIndexNumber(0);
                info.setTargetPorts(ports);
                info.setTargetIps(targetIps);

                data.setData(Arrays.asList(info));
                // 转换IP为简写
                data.toConvertShortIP();;
                String json = JsonUtils.obj2json(data);

                MultiValueMap<String, Object> paramMap = new LinkedMultiValueMap<>();
                paramMap.add("topic", topic);
                paramMap.add("queryParam", json);
                try {
                    ResponseEntity<Result> entity = restTemplate.postForEntity(testserverip, paramMap, Result.class);
                    if (entity != null) {
                        return entity.getBody();
                    }
                } catch (Exception e) {
                    log.error(e.getMessage());
                }
            } else {
                //批量
                if (files == null || files.isEmpty()) {
                    return new Result<>(MessageEnum.NO_FILE);
                }
                fileFormatCheck("xlsx", files);

                boolean isIcmp = false;
                if (reachableQuery.getDialType() != FIGURE_3 && reachableQuery.getDialType() != FIGURE_6) {
                    isIcmp = true;
                }
                //解析excel文件
                List<List<Object>> excelDataList;
                try {
                    excelDataList = ExcelUtils.readExcel(files.getInputStream(), 0, 1, null, 0, 3);
                    if (excelDataList == null || excelDataList.isEmpty()) {
                        return new Result<>(MessageEnum.EXEL_ERROR);
                    }
                } catch (Exception e
                ) {
                    log.error("reachable-executeValidate Error={}", e.getMessage(), e);
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("checkoutReport.TUFIIPRI"));
                }
                //转换为对象信息
                List<ReachableDialTargetInfo> targetInfoList = new ArrayList<>();
                int size = excelDataList.size();
                if (size > FIGURE_2000) {
                    return new Result<>(MessageEnum.ERROR_DATA_SIZE);
                }
                ReachableDialTargetInfo reachableDialTargetInfo = null;
                List<String> errorList = new ArrayList<>();
                StringBuffer correctData = new StringBuffer();//正确数据
                long ipNum = 0;
                for (int i = 0; i < size; i++) {

                    StringBuffer errorData = new StringBuffer();//错误数据
                    List<Object> dataList = excelDataList.get(i);
                    reachableDialTargetInfo = new ReachableDialTargetInfo();
                    reachableDialTargetInfo.setIndexNumber(i);
                    Object targetIpObj = dataList.get(1);
                    Object portObj = dataList.get(2);

                    if (targetIpObj == null || StringUtils.isEmpty(targetIpObj.toString().trim())) {
                        errorData.append(localeMessage.getMessage("reachability.No."));
                        errorData.append(i + 1);
                        errorData.append(localeMessage.getMessage("reachability.RTRTIIE"));
                        errorList.add(errorData.toString());
                        continue;
                    } else {
                        targetIps = String.valueOf(targetIpObj);
                        String[] ips = targetIps.split("-");
                        if (!checkTargetIp(ips)) {
                            errorData.append(localeMessage.getMessage("reachability.No."));
                            errorData.append(i + 1);
                            errorData.append(localeMessage.getMessage("reachability.OTISE"));
                            errorList.add(errorData.toString());
                            continue;
                        }
                        if (ips.length == 1) {
                            targetIps = targetIps + "-" + targetIps;
                        } else if (!clickIps(targetIps) || ips.length > 2) {
                            errorData.append(localeMessage.getMessage("reachability.No."));
                            errorData.append(i + 1);
                            errorData.append(localeMessage.getMessage("reachability.OTISE"));
                            errorList.add(errorData.toString());
                            continue;
                        }
                        ipNum += sumIps(targetIps);

                        String portStr = "";
                        if (isIcmp) {
                            if (portObj == null || StringUtils.isEmpty(portObj.toString().trim())) {
                                errorData.append(localeMessage.getMessage("reachability.No."));
                                errorData.append(i + 1);
                                errorData.append(localeMessage.getMessage("reachability.OKPortIsEmpty"));
                                errorList.add(errorData.toString());
                                continue;
                            }
                            portStr = portObj.toString();
                            if (portStr.contains(".")) {//处理读取excel为小数情况
                                portStr = portStr.substring(0, portStr.indexOf("."));
                            }
                            String[] ports = portStr.split(",");
                            boolean flag = false;
                            for (String port : ports) {
                                boolean b = Pattern.matches(regex, port);
                                if (!b) {
                                    errorData.append(localeMessage.getMessage("reachability.No."));
                                    errorData.append(i + 1);
                                    errorData.append(localeMessage.getMessage("reachability.OTPIIIIRTBW"));
                                    errorList.add(errorData.toString());
                                    flag = true;
                                }
                            }
                            if (flag) {
                                continue;
                            }
                        }

                        reachableDialTargetInfo.setTargetIps(targetIps);
                        reachableDialTargetInfo.setTargetPorts(portStr);
                        correctData.append(targetIps);
                        correctData.append("\r\n");
                        targetInfoList.add(reachableDialTargetInfo);
                    }
                }
                if (ipNum > FIGURE_2000) {
                    return new Result<>(MessageEnum.ERROR_DATA_SIZE);
                }

                if (targetInfoList.size() == 0) {
                    return new Result<>(MessageEnum.FAIL, errorList);
                } else {

                    data.setData(targetInfoList);
                    // 转换IP为简写
                    data.toConvertShortIP();;
                    String json = JsonUtils.obj2json(data);

                    MultiValueMap<String, Object> paramMap = new LinkedMultiValueMap<>();
                    paramMap.add("topic", topic);
                    paramMap.add("queryParam", json);
                    ResponseEntity<Result> entity = restTemplate.postForEntity(testserverip, paramMap, Result.class);
                    if (entity != null) {
                        Result result = entity.getBody();
                        result.setData(errorList);
                        return result;
                    }
                }
            }

        } catch (Exception e) {
            log.error("reachable-executeValidate Error={}", e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    private Result<?> vliatedData(ReachableQuery reachableQuery) {
        if (StringUtils.isBlank(reachableQuery.getProbeIp()) || null == reachableQuery.getProbeIp()) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("reachability.PETPI"));
        }
        String shortProbeIp = IpVerify.getShortIPv6(reachableQuery.getProbeIp());
        Integer probeIpCount = reachabilityService.getSysGetherByProbeIp(shortProbeIp);
        if (probeIpCount == 0) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("reachability.PETCPI"));
        }
        if (IpVerify.verifyIPv4(reachableQuery.getProbeIp())) {
            try {
                int probeIpNum = Integer.parseInt(reachableQuery.getProbeIp());
                if (probeIpNum <= 0 || probeIpNum > 0) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("reachability.PETCPI"));
                }
            } catch (Exception e) {

            }
        }
        if (StringUtils.isBlank(reachableQuery.getCode()) || null == reachableQuery.getCode()) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("reachability.PETPC"));
        }
        try {
            int codeNum = Integer.parseInt(reachableQuery.getCode());
            if (codeNum <= 0 || codeNum > 0) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("reachability.PETCPC"));
            }
        } catch (Exception e) {

        }
        //校验code
        String code = reachableQuery.getCode();
        Integer count = reachabilityService.getSysGetherByCode(code);
        if (count == 0) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("reachability.PETCPC"));
        }

        //校验端口
        String ports = reachableQuery.getPorts();
        if (StringUtils.isBlank(ports)) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("reachability.PETPP"));
        }
        Integer dialType = reachableQuery.getDialType();
        if (dialType.equals(FIGURE_4)) {
            if (StringUtils.isEmpty(ports)) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("reachability.PETPFTT"));
            }
        }

        if (StringUtils.isNotBlank(ports)) {
            //  ICMP Trace 不验证端口信息。
            if (!dialType.equals(FIGURE_3) && !dialType.equals(FIGURE_6)) {
                //是整数转换成int
                try {
                    String[] portSplit = ports.split(",");
                    for (String port : portSplit) {
                        Integer portInt = Integer.parseInt(port);
                        if (portInt < 20 || portInt > 60000) {
                            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("reachability.TPPOAI2"));
                        }
                    }
                } catch (Exception e) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("reachability.PETCPP"));
                }
            }

        }

        return new Result<>(MessageEnum.SUCCESS);
    }

    private boolean clickIps(String targetIps) {
        String[] ips = targetIps.split("-");
        String ip1 = ips[0];
        String ip2 = ips[1];
        BigInteger longIp1 = IPPoolUtil.ip2intToIpv6(ip1);
        BigInteger longIp2 = IPPoolUtil.ip2intToIpv6(ip2);
        if (longIp1.compareTo(longIp2) > 0) {
            return false;
        }
        if (IpVerify.verifyIPv4(ip1)) {
            if (!IPPoolUtil.isSameIPv4Subnet(ip1, ip2)) {
                return false;
            }
        }
        return true;
    }

    private long sumIps(String targetIps) {
        String[] ips = targetIps.split("-");
        BigInteger ip1 = IPPoolUtil.ip2intToIpv6(ips[0]);
        BigInteger ip2 = IPPoolUtil.ip2intToIpv6(ips[1]);
        BigInteger integer = ip2.subtract(ip1);
        return integer.longValue();

    }

    @GetMapping("/getReachableTestFileMould")
    
    public void getReachableTestFileMould(HttpServletRequest request, HttpServletResponse response) {
        OutputStream os = null;
        try {

            String fileName = localeMessage.getMessage("reachability.RVIT");
            response.setContentType("application/vnd.ms-excel;charset=utf-8");
            String fileNameStr = null;
            String userAgent = request.getHeader("user-agent").toLowerCase();
            if (userAgent.contains(MSIE) || userAgent.contains(LIKE_GECKO)) {
                fileNameStr = URLEncoder.encode(fileName, "UTF-8");
            } else {
                fileNameStr = new String(fileName.toString().getBytes(), "ISO-8859-1");//file_name = URLEncoder.encode(file_name,"UTF-8");
            }
            response.setHeader("Content-Disposition", "attachment;fileName=" + fileNameStr);

            //write excel file
            //1、title
            List<String> titles = new ArrayList<>();
            titles.add(localeMessage.getMessage("analysis.serialNumber"));
            titles.add(localeMessage.getMessage("reachability.TIAS"));
            titles.add(localeMessage.getMessage("probeTask.targetPort"));


            os = response.getOutputStream();
            Workbook book = new XSSFWorkbook();
            book.createSheet(localeMessage.getMessage("reachability.RVIT"));
            ExcelUtils.writeDataToWorkbook(titles, new ArrayList<>(), book, 0);
            ExcelUtils.writeWorkbookToOutputStream(book, os);
            os.flush();
        } catch (Exception e) {
            log.error(localeMessage.getMessage("reachability.EWDRVIT") + e.getMessage(), e);
        } finally {
            if (os != null) {
                try {
                    os.flush();
                    os.close();
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
        }
    }

    @PostMapping("/deleteReachableData")
//    
    
    public Result<?> deleteReachableData(HttpServletRequest request) {
        try {
            String tokenId = request.getHeader("tokenId");//用户标志
            CacheUtil.remove(tokenId + "_2");
            LogContent data = new LogContent();
//            data.setId(tokenId);
            return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            log.error(localeMessage.getMessage("reachability.RRVRE") + e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    @PostMapping("/getDialList")
    
    
    public Result<?> getDialList(HttpServletRequest request, Integer pageNo, Integer pageSize, ReachableQuery reachableQuery) {
        try {
            pageNo = pageNo == null ? 1 : pageNo;
            pageSize = pageSize == null ? 10 : pageSize;
            String tokenId = request.getHeader("tokenId");//用户标志
            //循环获取结果集
            long time = 60000;
            while (true) {
                if (time <= 0) {
                    return returnFailDialList(pageNo, pageSize, reachableQuery);
                }
                Object data = CacheUtil.get(tokenId + "_2");
                if (Objects.nonNull(data)) {
                    DialTestResult result = (DialTestResult) data;
                    List<DialTestData> resultData = result.getResult();
                    int totalCount = resultData.size();
                    int remainder = totalCount % pageSize;
                    int pageCount = (remainder > 0) ? totalCount / pageSize + 1 : totalCount / pageSize;
                    List<DialTestData> testData = resultData.stream().sorted(Comparator.comparing(DialTestData::getType)).collect(Collectors.toList());

                    List<DialTestData> pagination = pagination(testData, pageNo, pageSize);
                    List<VReachableData> list = new LinkedList<>();
                    for (DialTestData dialTestData : pagination) {
                        VReachableData reachableData = new VReachableData();
                        reachableData.setTargetIp(dialTestData.getTargetIp());
                        reachableData.setTargetPort(dialTestData.getTargetPorts());
                        reachableData.setDialType(result.getDialType());
                        reachableData.setConnPort(dialTestData.getConnPort());
                        reachableData.setType(dialTestData.getType());
                        reachableData.setRoutePath(dialTestData.getRoutePath());
                        list.add(reachableData);
                    }
                    MyPage<VReachableData> page = new MyPage<>();
                    page.setTotal(totalCount);
                    page.setCurrent(pageNo);
                    page.setPages(pageCount);
                    page.setSize(pageSize);
                    page.setRecords(list);
                    return new Result<>(MessageEnum.SUCCESS, page);
                }
                Thread.sleep(1000);
                time -= 1000;
            }
        } catch (Exception e) {
            log.error(localeMessage.getMessage("reachability.EWOTDTRLFRVE"), e);
        }
        MyPage<VReachableData> page = new MyPage<>();
        page.setTotal(0);
        page.setCurrent(pageNo);
        page.setPages(0);
        page.setSize(pageSize);
        page.setRecords(Collections.EMPTY_LIST);
        return new Result<>(MessageEnum.SUCCESS, page);
    }

    /**
     * 返回失败原因
     *
     * @param pageNo
     * @param pageSize
     * @param reachableQuery
     * @return
     */
    private Result<?> returnFailDialList(Integer pageNo, Integer pageSize, ReachableQuery reachableQuery) {
        MyPage<VReachableData> page = new MyPage<>();
        List<VReachableData> list = new LinkedList<>();
        page.setTotal(1);
        page.setCurrent(pageNo);
        page.setPages(1);
        page.setSize(pageSize);
        VReachableData reachableData = new VReachableData();
        reachableData.setTargetIp(reachableQuery.getTargetIps());
        reachableData.setTargetPort(reachableQuery.getPorts());
        reachableData.setDialType(reachableQuery.getDialType());
        reachableData.setConnPort("");
        reachableData.setType(1);
        reachableData.setRoutePath("");
        list.add(reachableData);
        page.setRecords(list);
        return new Result<>(MessageEnum.SUCCESS, page);
    }


    @GetMapping("/downloadDialResult")
//    
    
    public void downloadDialResult(HttpServletRequest request, HttpServletResponse response,
                                   Integer pageNo, Integer pageSize, ReachableQuery reachableQuery) {
        OutputStream out = null;
        try {
            DialTestResult result = null;
            String tokenId = request.getHeader("tokenId");
            String key = tokenId + "_2";
            Object o = CacheUtil.get(key);
            if (Objects.isNull(o)) {
                // 防止导出的excel表格为空,new 一个空的对象
                result = new DialTestResult();
                result.setResult(Collections.EMPTY_LIST);
            } else {
                result = (DialTestResult) CacheUtil.get(key);
            }
            //准备导出
            String sheetName = localeMessage.getMessage("reachability.RVRS");

            XSSFWorkbook xw = new XSSFWorkbook();
            XSSFSheet xs = xw.createSheet(sheetName);
            XSSFRow rowHead = xs.createRow(0);
            //设置行高
            rowHead.setHeight((short) 400);
            //设置边框
            XSSFCellStyle style = xw.createCellStyle();
            XSSFFont font = xw.createFont();
            //设置粗体字体
            style.setFont(font);
            // 设置背景色
            style.setFillForegroundColor(HSSFColor.GREY_25_PERCENT.index);
            style.setFillPattern(HSSFCellStyle.SOLID_FOREGROUND);
            //设置底边框;
            style.setBorderBottom(HSSFCellStyle.BORDER_THIN);
            //设置底边框颜色;
            style.setBottomBorderColor(HSSFColor.BLACK.index);
            //设置左边框;
            style.setBorderLeft(HSSFCellStyle.BORDER_THIN);
            //设置左边框颜色;
            style.setLeftBorderColor(HSSFColor.BLACK.index);
            //设置右边框;
            style.setBorderRight(HSSFCellStyle.BORDER_THIN);
            //设置右边框颜色;
            style.setRightBorderColor(HSSFColor.BLACK.index);
            //设置顶边框;
            style.setBorderTop(HSSFCellStyle.BORDER_THIN);
            //设置顶边框颜色;
            style.setTopBorderColor(HSSFColor.BLACK.index);
            //水平居中
            style.setAlignment(HorizontalAlignment.CENTER);
            //垂直居中
            style.setVerticalAlignment(VerticalAlignment.CENTER);
            //处理标题行并设置样式
            List<String> headList = getHeadList();
            for (int i = 0; i < headList.size(); i++) {
                XSSFCell cell = rowHead.createCell(i);
                cell.setCellStyle(style);
                cell.setCellValue(headList.get(i));

                //设置行宽
                xs.setColumnWidth(i, 256 * 14 + 184);
            }

            //处理数据
            int i = 0;
            for (DialTestData data : result.getResult()) {
                boolean flag = result.getDialType() == null || result.getDialType() == 3 || result.getDialType() == 6;
                boolean connPortFlag = false;
                if (null != result.getDialType()) {
                    connPortFlag = (data.getType() == 1 || result.getDialType() == 3 || result.getDialType() == 6) ? true : false;
                }
                int index = 0;
                XSSFRow rowi = xs.createRow(++i);

                rowi.createCell(index++).setCellValue(data.getTargetIp());
                rowi.createCell(index++).setCellValue(flag ? "--" : data.getTargetPorts());
                rowi.createCell(index++).setCellValue(getDialType(result.getDialType()));
                if (result.getDialType() > 3) {
                    rowi.createCell(index++).setCellValue("--");
                } else {
                    rowi.createCell(index++).setCellValue(data.getRoutePath());
                }
                rowi.createCell(index++).setCellValue(connPortFlag == true ? "--" : data.getConnPort());
                rowi.createCell(index++).setCellValue(data.getType() == 0 ? localeMessage.getMessage("backup.success") : localeMessage.getMessage("alarmList.fail"));
            }

            SimpleDateFormat formatter = new SimpleDateFormat("yyyy-MM-dd");
            String fileTime = formatter.format(new Date());
            String fileName = localeMessage.getMessage("reachability.RVRS") + fileTime + "-" + (int) ((Math.random() * 9 + 1) * 1000) + ".xlsx";
            //解决不同浏览器下载文件名乱码
            String agent = request.getHeader("User-Agent");
            String finalFileName = null;
            if (null != agent && -1 != agent.indexOf(MSIE_UP) || null != agent
                    && -1 != agent.indexOf("Trident") || null != agent && -1 != agent.indexOf("Edge")
            ) {//解决IE/edge浏览器中文乱码
                finalFileName = URLEncoder.encode(fileName, "UTF8");
            } else {//其他浏览器中文乱码
                finalFileName = new String(fileName.getBytes("GBK"), "iso-8859-1");
            }
            //设置头部信息
            response.setHeader("Content-disposition", "attachment;filename=" + finalFileName);
            out = response.getOutputStream();
            xw.write(out);

        } catch (Exception e) {
            log.info(localeMessage.getMessage("reachability.FTERVRS"), e.getMessage());
        } finally {
            if (out != null) {
                try {
                    out.close();
                } catch (IOException e) {
                    log.info(localeMessage.getMessage("reachability.OSCF"), e.getMessage());
                }
            }
        }
    }

    private List<String> getHeadList() {
        List<String> headList = new ArrayList<>();
        headList.add(localeMessage.getMessage("alarmDegradationPath.TargetIP"));
        headList.add(localeMessage.getMessage("probeTask.targetPort"));
        headList.add(localeMessage.getMessage("reachability.DialTestMethod"));
        headList.add(localeMessage.getMessage("reachability.path"));
        headList.add(localeMessage.getMessage("reachability.connectivity"));
        headList.add(localeMessage.getMessage("reachability.accessibility"));
        return headList;
    }

    private String getDialType(Integer dialType) {
        String dialTypeStr = "";
        if (dialType == 1) {
            dialTypeStr = "TCP Trace";
        } else if (dialType == FIGURE_2) {
            dialTypeStr = "UDP Trace";
        } else if (dialType == FIGURE_3) {
            dialTypeStr = "ICMP Trace";
        } else if (dialType == FIGURE_4) {
            dialTypeStr = "TCP Ping";
        } else if (dialType == FIGURE_5) {
            dialTypeStr = "UDP Ping";
        } else if (dialType == FIGURE_6) {
            dialTypeStr = "ICMP Ping";
        }
        return dialTypeStr;
    }


    private boolean checkTargetIp(String[] ips) {
        for (String ip : ips) {
            if (!IPPoolUtil.isIp(ip)) {
                return false;
            }
        }
        return true;
    }


    /**
     * 内存分页
     *
     * @param records  待分页的数据
     * @param pageNum  当前页码
     * @param pageSize 每页显示的条数
     * @return 分页之后的数据
     */
    public static <T> List<T> pagination(List<T> records, int pageNum, int pageSize) {
        if (CollectionUtils.isEmpty(records)) {
            return Collections.emptyList();
        }
        int totalCount = records.size();
        int remainder = totalCount % pageSize;
        int pageCount = (remainder > 0) ? totalCount / pageSize + 1 : totalCount / pageSize;
        if (remainder == 0) {
            return records.stream().skip((pageNum - 1) * pageSize).limit(pageSize).collect(Collectors.toList());
        } else {
            if (pageNum == pageCount) {
                return records.stream().skip((pageNum - 1) * pageSize).limit(totalCount).collect(Collectors.toList());
            } else {
                return records.stream().skip((pageNum - 1) * pageSize).limit(pageSize).collect(Collectors.toList());
            }
        }
    }


}
