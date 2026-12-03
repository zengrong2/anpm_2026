package com.wdkj.plugs.virt.service.impl;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.google.common.collect.Lists;
import com.wdkj.plugs.core.model.po.CodeTable;
import com.wdkj.plugs.core.model.po.Org;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.service.ISecretKeyService;
import com.wdkj.plugs.exception.BusinessException;
import com.wdkj.plugs.model.bo.VirtHostConfigQuery;
import com.wdkj.plugs.model.bo.VirtHostConfigUpdateStateVo;
import com.wdkj.plugs.model.po.SysGether;
import com.wdkj.plugs.model.po.VirtHostConfigPO;
import com.wdkj.plugs.model.to.VirtHostInfoResult;
import com.wdkj.plugs.model.vo.virt.VirtHostConfigCreateVo;
import com.wdkj.plugs.model.vo.virt.VirtHostConfigUpdateVo;
import com.wdkj.plugs.model.vo.virt.VirtHostConfigVo;
import com.wdkj.plugs.utils.check.CheckParamsUtils;
import com.wdkj.plugs.utils.check.CheckUtil;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.*;
import com.wdkj.plugs.utils.ip.IpVerify;
import com.wdkj.plugs.virt.dao.mysql.VirtHostCollectDataMapper;
import com.wdkj.plugs.virt.dao.mysql.VirtHostConfigMapper;
import com.wdkj.plugs.virt.service.IVirtHostConfigService;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.web.multipart.MultipartFile;

import jakarta.annotation.Resource;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;


/**
 * 虚拟机配置 服务实现类
 *
 * @author zhengxingquan
 * @since 2023-11-28
 */
@Service
public class VirtHostConfigServiceImpl implements IVirtHostConfigService {


    private static Logger log = LoggerFactory.getLogger(VirtHostConfigServiceImpl.class);

    @Resource
    private VirtHostConfigMapper virtHostConfigMapper;
    @Resource
    private VirtHostCollectDataMapper virtHostCollectDataMapper;

    @Resource
    private IOrgQueryService orgQueryService;

    @Resource
    private IVirtHostConfigService virtHostConfigService;

    @Resource
    private ISecretKeyService secretKeyService;

    @Resource
    private IVirtHostConfigUploadFileService virtHostConfigUploadFileService;

    @Override
    public List<VirtHostConfigVo> list(List<Integer> orgIds) {
        PageBounds pageBounds = new PageBounds(1, 1000000);
        VirtHostConfigQuery query = new VirtHostConfigQuery();
        query.setOrgIds(orgIds);
        PageList<VirtHostConfigPO> page = virtHostConfigMapper.selectBySelective(query, pageBounds);
        if (!CollectionUtils.isEmpty(page)) {
            return page.stream().map(data -> {
                VirtHostConfigVo to = VirtHostConfigVo.to(data);
                to.setApiPassword(null);
                to.setApiUser(null);
                to.setServerPublicKeyFile(null);
                to.setClientPrivateKeyFile(null);
                to.setClientPublicKeyFile(null);
                to.toLabelName();
                return to;
            }).collect(Collectors.toList());
        }
        return Collections.EMPTY_LIST;
    }

    @Override
    public PageList<VirtHostConfigVo> page(User user, VirtHostConfigQuery query) {

        if (StringUtils.isNotBlank(query.getKeyWords())) {
            List<Integer> getherIds = virtHostConfigMapper.getProbeListByNames(query.getKeyWords());
            if (!CollectionUtils.isEmpty(getherIds)) {
                query.setGetherIdsByKeyWords(getherIds);
            } else {
                // 默认值
                query.setGetherIdsByKeyWords(Lists.newArrayList(-9999));
            }
        }
        // 启用中
        if (Objects.nonNull(query.getState())) {
            if (query.getState() == StatusEnum.STATUS1.code()) {
                query.setState(null);
                query.setStates(
                        Lists.newArrayList(StatusEnum.STATUS1.code(),
                                StatusEnum.STATUS2.code(),
                                StatusEnum.STATUS3.code(),
                                StatusEnum.STATUS4.code(),
                                StatusEnum.STATUS5.code()));
            }
        }
        PageBounds pageBounds = new PageBounds(query.getPageNo(), query.getPageSize());
        PageList<VirtHostConfigPO> page = virtHostConfigMapper.selectBySelective(query, pageBounds);
        List<VirtHostConfigVo> collect = Collections.EMPTY_LIST;
        if (!CollectionUtils.isEmpty(page)) {
            final List<Org> orgs = orgQueryService.queryAllOrg();
            final List<SysGether> sysGethers = virtHostConfigMapper.queryGetherAll();
            // 查询虚拟机数量
            List<VirtHostInfoResult> virtHostInfoResults = virtHostConfigMapper.queryHostInfoByHostId(page.stream().map(VirtHostConfigPO::getId).collect(Collectors.toList()));
            Map<Integer, VirtHostInfoResult> infoResultMap = new HashMap<>(20);
            if (!CollectionUtils.isEmpty(virtHostInfoResults)) {
                infoResultMap.putAll(virtHostInfoResults.stream().collect(Collectors.toMap(VirtHostInfoResult::getId, t -> t)));
            }
            collect = page.stream().map(data -> {
                VirtHostConfigVo configVo = VirtHostConfigVo.to(data);
                configVo.setVmNumber(0);
                configVo.toLabelName();

                virtHostConfigUploadFileService.settingFileName(data, configVo);

                configVo.setApiPassword(decrypt(data.getApiPassword()));
                configVo.setApiUser(decrypt(data.getApiUser()));

                VirtHostInfoResult virtHostInfoResult = infoResultMap.get(data.getId());
                if (Objects.nonNull(virtHostInfoResult)) {
                    configVo.setVmNumber(virtHostInfoResult.getVmCount());
                    configVo.setLastTime(DateUtil.secondToDate(virtHostInfoResult.getLastCollectorTime()));
                }
                if (Objects.nonNull(data.getOrgId())) {
                    Org orgFirst = orgs.stream().filter(org -> Objects.equals(data.getOrgId(), org.getId())).findFirst().orElse(null);
                    if (Objects.nonNull(orgFirst)) {
                        configVo.setOrgName(orgFirst.getOrgName());
                    }
                }
                if (Objects.nonNull(data.getGetherId())) {
                    SysGether gethersFirst = sysGethers.stream().filter(org -> Objects.equals(data.getGetherId(), org.getId())).findFirst().orElse(null);
                    if (Objects.nonNull(gethersFirst)) {
                        configVo.setGetherName(gethersFirst.getName());
                        if (Objects.nonNull(gethersFirst.getStatus()) &&
                                StatusEnum.STATUS2.code() == gethersFirst.getStatus()) {
                            configVo.setErrMsg(EnumTypeHandleUtils.getMessage("probeTask.TPIOPCTP"));
                        }
                    }
                }
                // 标识新建任务，但是没有采集数据
                if (configVo.getVmNumber() == 0 && configVo.getState() == StatusEnum.STATUS1.code()) {
                    configVo.setState(StatusEnum.STATUS5.code());
                }
                Integer state = configVo.getState();
                //
                if (StatusEnum.STATUS1.code() == state) {
                    //   判断是否超过设定周期上报
                    CodeTable not_reported = new CodeTable(EnumTypeHandleUtils.getMessage("probeTask.NDRFMTP"), "3");
                    String updateTs = configVo.getLastTime();
                    Integer cycles = Integer.valueOf(not_reported.getValue());
                    // 分钟
                    Integer dialInterval = configVo.getGetherInterval();
                    int outSecond = dialInterval * cycles * 60;
                    //  最新上报时间
                    LocalDateTime compareTime = null;
                    try {
                        //  最新上报时间  如果没得最新上报时间 就用任务创建时间
                        compareTime = LocalDateTime.parse(updateTs, DateTimeFormatter.ofPattern(DateUtil.YYYYMMDDHHMMSS));
                    } catch (Exception e) {
                        compareTime = configVo.getCreateTime();
                    }
                    // 允许最晚上报时间
                    LocalDateTime lastTime = LocalDateTime.now().minusSeconds(outSecond);
                    if (compareTime.isBefore(lastTime)) {
                        configVo.setErrMsg(EnumTypeHandleUtils.getMessage("probeTask.NDRFMTP").replace("{}", String.valueOf(cycles)));
                    }
                }

                //  0--暂停，1-启用 ,2--主机连接失败，3--主机采集失败，4--采集器离线 ， 5 未检测
//                if (StatusEnum.STATUS0.code() == state) {
//                    configVo.setState(StatusEnum.STATUS0.code());
//                    configVo.setErrMsg(null);
//                } else if (StatusEnum.STATUS1.code() == state) {
//                    configVo.setState(StatusEnum.STATUS1.code());
//                } else if (StatusEnum.STATUS2.code() == state) {
//                    configVo.setErrMsg(getErrorMsg(EnumTypeHandleUtils.getMessage("virt_host_connection_failure_error"), configVo.getErrMsg()));
//                } else if (StatusEnum.STATUS3.code() == state) {
//                    configVo.setErrMsg(getErrorMsg(EnumTypeHandleUtils.getMessage("virt_host_collection_failure_error"), configVo.getErrMsg()));
//                } else if (StatusEnum.STATUS4.code() == state) {
//                    configVo.setErrMsg(EnumTypeHandleUtils.getMessage("virt_host_collector_offline_error"));
//                }
                // 转换错误详情
                String errMsg = configVo.getErrMsg();
                int code = ErrMsgEnum.code(errMsg);
                if (code != 0) {
                    configVo.setErrMsg(ErrMsgEnum.lable(code));
                }
//                if (ErrMsgEnum.VIR_RECV_ERROR.lable().equals(errMsg)) {
//                    configVo.setErrMsg(ErrMsgEnum.lable(ErrMsgEnum.VIR_RECV_ERROR.code()));
//                } else if (ErrMsgEnum.VIR_CONNECT_ERROR.lable().equals(errMsg)) {
//                    configVo.setErrMsg(ErrMsgEnum.lable(ErrMsgEnum.VIR_CONNECT_ERROR.code()));
//                } else if (ErrMsgEnum.VIR_AUTH_ERROR.lable().equals(errMsg)) {
//                    configVo.setErrMsg(ErrMsgEnum.lable(ErrMsgEnum.VIR_AUTH_ERROR.code()));
//                } else if (ErrMsgEnum.VIR_NO_DATA_ERROR.lable().equals(errMsg)) {
//                    configVo.setErrMsg(ErrMsgEnum.lable(ErrMsgEnum.VIR_NO_DATA_ERROR.code()));
//                } else if (ErrMsgEnum.VIR_IP_ERROR.lable().equals(errMsg)) {
//                    configVo.setErrMsg(ErrMsgEnum.lable(ErrMsgEnum.VIR_IP_ERROR.code()));
//                }
                // 未检测
//                if (StatusEnum.STATUS5.code() == state) {
//                    configVo.setState(StatusEnum.STATUS1.code());
//                    configVo.setErrMsg(EnumTypeHandleUtils.getMessage("virt_host_collector_not_monitored_error"));
//                }
                return configVo;
            }).collect(Collectors.toList());
        }
        return new PageList(collect, page.getPaginator());
    }

    private String getErrorMsg(String title, String errorMsg) {
        String error = "";
        if (StringUtils.isNotBlank(title)) {
            error = title;
        }
        if (StringUtils.isNotBlank(errorMsg)) {
            String errorMsgStr = new String(errorMsg);
            errorMsgStr = errorMsgStr.toLowerCase();
            if (errorMsgStr.contains("cannot recv data")) {
                // 无法接收数据
                errorMsgStr = EnumTypeHandleUtils.getMessage("virt_host_cannot_recv_data");
            } else if (errorMsgStr.contains("no route to host")) {
                // 没有到主机的路由
                errorMsgStr = EnumTypeHandleUtils.getMessage("virt_host_no_route_to_host");
            } else if (errorMsgStr.contains("connect timed out")) {
                // 连接超时
                errorMsgStr = EnumTypeHandleUtils.getMessage("virt_host_connec_timed_out");
            } else if (errorMsgStr.contains("username can be null")) {
                // 用户名不能为空
                errorMsgStr = EnumTypeHandleUtils.getMessage("virt_host_username_can_be_null");
            } else if (errorMsgStr.contains("none of url")) {
                // url 地址不能为空
                errorMsgStr = EnumTypeHandleUtils.getMessage("virt_host_url_can_be_null");
            } else {
                errorMsgStr = errorMsg;
            }
            error += "(";
            error += errorMsgStr;
            error += ")";
        }
        return error;
    }

    private String decrypt(String value) {
        String realValueByWeb = null;
        try {
            realValueByWeb = secretKeyService.getRealValueByWeb(value);
        } catch (Exception e) {
            log.error("解密失败 error=> e", e);
        }
        return realValueByWeb;
    }


    @Override
    public VirtHostConfigVo getInfoById(Integer id) {
        VirtHostConfigPO po = virtHostConfigMapper.selectByPrimaryKey(id);
        if (Objects.isNull(po)) {
            log.info("VirtHostConfigServiceImpl -> getInfoById 数据不存在");
            BusinessException.to(MessageEnum.IS_NOT_EXIST.lable());
        }
        VirtHostConfigVo vo = new VirtHostConfigVo();
        BeanUtils.copyProperties(po, vo);
        return vo;
    }

    @Override
    public void getInfoByIds(List<Integer> ids) {
        List<VirtHostConfigPO> poList = virtHostConfigMapper.selectByIds(ids);
        if (Objects.isNull(poList) || poList.size() == 0) {
            log.info("VirtHostConfigServiceImpl -> getInfoById 数据不存在");
            BusinessException.to(MessageEnum.IS_NOT_EXIST.lable());
        }
    }

    @Override
    public void checkParam(VirtHostConfigCreateVo request,
                           User user,
                           VirtHostConfigUploadFileServiceImpl.ServerFile file,
                           Integer id) throws Exception {

        Integer orgId = request.getOrgId();
        //验证机构
        String error = CheckParamsUtils.nullFilter(orgId, EnumTypeHandleUtils.getMessage("alarmDegradationPath.mechanism"));
        if (StringUtils.isNotEmpty(error)) {
            BusinessException.to(error);
        }
        Org org = orgQueryService.findOrgById(orgId);
        if (org == null) {
            BusinessException.to(EnumTypeHandleUtils.getMessage("checkoutReport.PETCO"));
        }

        Integer getherId = request.getGetherId();
        List<SysGether> sysGethers = virtHostConfigMapper.getSnmpListByAuthorizedOrgId(orgId);
        SysGether gether = sysGethers.stream().filter(item -> Objects.equals(item.getId(), getherId)).findFirst().orElse(null);
        if (gether == null) {
            BusinessException.to(EnumTypeHandleUtils.getMessage("probeTask.PETCCN"));
        }


        // 验证是否存在数据了
        if (StringUtils.isNotBlank(request.getIp())) {
            VirtHostConfigQuery configQuery = new VirtHostConfigQuery();
            configQuery.setGetherId(request.getGetherId());
            if (Objects.nonNull(id)) {
                configQuery.setIdNot(id);
            }
            // 这里比较用缩写形式来比较
            String ip = IpVerify.getShortIPv6(request.getIp());
            List<VirtHostConfigPO> hostConfigPOAll = virtHostConfigMapper.listBySelective(configQuery);
            if (!CollectionUtils.isEmpty(hostConfigPOAll)) {

                VirtHostConfigPO hostConfigPO = hostConfigPOAll.stream().filter(configPO -> {
                    if (ip.equalsIgnoreCase(IpVerify.getShortIPv6(configPO.getIp()))) {
                        return true;
                    }
                    return false;
                }).findAny().orElse(null);
                if (hostConfigPO != null) {
                    if (hostConfigPO.getOrgId().equals(orgId)) {
                        BusinessException.to(EnumTypeHandleUtils.getMessage("VirtHostIPVerify.Exists2"));
                    } else {
                        BusinessException.to(String.format(EnumTypeHandleUtils.getMessage("VirtHostIPVerify.Exists"), org.getOrgName()));
                    }
                }
            }
        }

        List<String> probeIds = request.getProbeIds();
        if (!CollectionUtils.isEmpty(probeIds)) {
            sysGethers = virtHostConfigMapper.getProbeListByAuthorizedOrgId(orgId);
            for (String probeId : probeIds) {
                gether = sysGethers.stream().filter(item -> Objects.equals(item.getCode(), probeId)).findFirst().orElse(null);
                if (gether == null) {
                    BusinessException.to(EnumTypeHandleUtils.getMessage("deviceDiscover.PETCDTPN"));
                }
            }

        }

        if (StringUtils.isNotBlank(request.getName())) {
            List<String> list = CheckUtil.extractChineseCharacters(request.getName());
            // 一个中文算两个字符
            String titleName = EnumTypeHandleUtils.getMessage("VirtHostExcelCellEnum.Name");
            if (!CollectionUtils.isEmpty(list) && list.size() > BaseConstant.FIGURE_60 / BaseConstant.FIGURE_2) {
                BusinessException.to("[" + titleName + EnumTypeHandleUtils.getMessage("interfaceManager.TheDataIsIllegal"));
            }
            // 英文状态
            List<String> listEn = CheckUtil.extractEnglishCharacters(request.getName());
            if (!CollectionUtils.isEmpty(listEn) && listEn.size() > BaseConstant.FIGURE_60) {
                BusinessException.to("[" + titleName + EnumTypeHandleUtils.getMessage("interfaceManager.TheDataIsIllegal"));
            }

            if (list.size() * BaseConstant.FIGURE_2 + listEn.size() > BaseConstant.FIGURE_60) {
                BusinessException.to("[" + titleName + EnumTypeHandleUtils.getMessage("interfaceManager.TheDataIsIllegal"));
            }

        }

        if (StringUtils.isNotBlank(request.getApiUserEncrypt())) {
            String userName = secretKeyService.getRealValueByWeb(request.getApiUserEncrypt());
            String titleName = EnumTypeHandleUtils.getMessage("VirtHostExcelCellEnum.Username");
            error = CheckParamsUtils.checkStringToBlankSpaceAndChinese(userName, "");
            if (StringUtils.isNotBlank(error)) {
                BusinessException.to("[" + titleName + EnumTypeHandleUtils.getMessage("interfaceManager.TheDataIsIllegal"));
            }
            if (userName.length() > BaseConstant.FIGURE_60) {
                BusinessException.to(EnumTypeHandleUtils.getMessage("VirtHostUsernameVerify.Format"));

            }
        }

        if (StringUtils.isNotBlank(request.getApiPasswordEncrypt())) {
            String password = secretKeyService.getRealValueByWeb(request.getApiPasswordEncrypt());
            String titleName = EnumTypeHandleUtils.getMessage("VirtHostExcelCellEnum.Password");
            error = CheckParamsUtils.checkStringToBlankSpaceAndChinese(password, "");
            if (StringUtils.isNotBlank(error)) {
                BusinessException.to("[" + titleName + EnumTypeHandleUtils.getMessage("interfaceManager.TheDataIsIllegal"));
            }
            if (password.length() > BaseConstant.FIGURE_60) {
                BusinessException.to(EnumTypeHandleUtils.getMessage("VirtHostPasswordVerify.NotEmpty"));

            }
        }
        if (Objects.nonNull(request.getVmHostType())) {
            if (VirtHostVmTypeEnum.KVM.getCode().equals(request.getVmHostType())) {

                // 验证端口
                if (Objects.isNull(request.getApiPort())) {
                    BusinessException.to(EnumTypeHandleUtils.getMessage("VirtHostPortVerify.NotEmpty"));
                } else {
                    if (request.getApiPort() < BaseConstant.FIGURE_0 || request.getApiPort() > BaseConstant.FIGURE_65535) {
                        String titleName = EnumTypeHandleUtils.getMessage("VirtHostExcelCellEnum.PORT");
                        BusinessException.to("[" + titleName + EnumTypeHandleUtils.getMessage("interfaceManager.TheDataIsIllegal"));
                    }
                }

                if (Objects.nonNull(request.getKvmTls()) && StatusEnum.STATUS1.code() == request.getKvmTls()) {
                    if (id == null) {
                        // 新增操作
                        if (Objects.isNull(file.getClientPrivateKeyFile())) {
                            BusinessException.to(EnumTypeHandleUtils.getMessage("ClientPrivateKeyFile.NotEmpty"));
                        }
                        if (Objects.isNull(file.getClientPublicKeyFile())) {
                            BusinessException.to(EnumTypeHandleUtils.getMessage("ClientPublicKeyFile.NotEmpty"));
                        }
                        if (Objects.isNull(file.getServerPublicKeyFile())) {
                            BusinessException.to(EnumTypeHandleUtils.getMessage("ServerPublicKeyFile.NotEmpty"));
                        }
                        // 检查参数格式
                        file.checkParam();
                    } else {
                        // 编辑
                        VirtHostConfigPO configPO = virtHostConfigMapper.selectByPrimaryKey(id);
                        if (Objects.isNull(configPO)) {
                            BusinessException.to(EnumTypeHandleUtils.getMessage("extract.DHBDOF"));
                        }
                        // 编辑操作，如果已经上传了，则不验证了。
                        if (Objects.isNull(file.getClientPrivateKeyFile()) && StringUtils.isBlank(configPO.getClientPrivateKeyFile())) {
                            BusinessException.to(EnumTypeHandleUtils.getMessage("ClientPrivateKeyFile.NotEmpty"));
                        }
                        if (Objects.isNull(file.getClientPublicKeyFile()) && StringUtils.isBlank(configPO.getClientPublicKeyFile())) {
                            BusinessException.to(EnumTypeHandleUtils.getMessage("ClientPublicKeyFile.NotEmpty"));
                        }
                        if (Objects.isNull(file.getServerPublicKeyFile()) && StringUtils.isBlank(configPO.getServerPublicKeyFile())) {
                            BusinessException.to(EnumTypeHandleUtils.getMessage("ServerPublicKeyFile.NotEmpty"));
                        }

                        // 验证格式
                        if (Objects.nonNull(file.getClientPrivateKeyFile())) {
                            file.checkClientPrivateKeyFileParam();
                        }
                        if (Objects.nonNull(file.getClientPublicKeyFile())) {
                            file.checkClientPublicKeyFileParam();
                        }
                        if (Objects.nonNull(file.getServerPublicKeyFile())) {
                            file.checkServerPublicKeyFileParam();
                        }
                    }
                }
            }
        }


    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void add(User user, VirtHostConfigCreateVo request, VirtHostConfigUploadFileServiceImpl.ServerFile file) throws Exception {
        virtHostConfigService.checkParam(request, user, file, null);
        VirtHostConfigPO po = new VirtHostConfigPO();
        BeanUtils.copyProperties(request, po);
        if (!CollectionUtils.isEmpty(request.getProbeIds())) {
            po.setProbeId(StringUtils.join(request.getProbeIds(), ","));
        } else {
            po.setProbeId(null);
        }
        po.setApiUser(request.getApiUserEncrypt());
        po.setApiPassword(request.getApiPasswordEncrypt());
        po.setCreateTime(LocalDateTime.now());
        po.setState(StatusEnum.STATUS1.code());
        po.setUpdateTs(Long.valueOf(DateUtil.getTs()));

        if (Objects.nonNull(request.getKvmTls()) &&
                StatusEnum.STATUS0.code() == request.getKvmTls()) {
            po.setClientPrivateKeyFile("");
            po.setClientPublicKeyFile("");
            po.setServerPublicKeyFile("");
        }
        virtHostConfigMapper.insert(po);

        if (Objects.nonNull(request.getKvmTls()) && StatusEnum.STATUS1.code() == request.getKvmTls()) {
            virtHostConfigUploadFileService.uploadFile(po, file);
        }
    }

    @Override
    public void uploadile(MultipartFile file) {
        VirtHostConfigPO configPO = virtHostConfigMapper.selectByPrimaryKey(6);
        if (Objects.isNull(configPO)) {
            BusinessException.to(EnumTypeHandleUtils.getMessage("phytopo.correctId"));
        }
        VirtHostConfigUploadFileServiceImpl.ServerFile file2 = new VirtHostConfigUploadFileServiceImpl.ServerFile();
        file2.setClientPrivateKeyFile(file);
        file2.setClientPublicKeyFile(file);
        file2.setServerPublicKeyFile(file);
        virtHostConfigUploadFileService.uploadFile(configPO, file2);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(User user, VirtHostConfigUpdateVo request, VirtHostConfigUploadFileServiceImpl.ServerFile file) throws Exception {
        virtHostConfigService.checkParam(request, user, file, request.getId());
        VirtHostConfigPO configPO = virtHostConfigMapper.selectByPrimaryKey(request.getId());
        if (Objects.isNull(configPO)) {
            BusinessException.to(EnumTypeHandleUtils.getMessage("extract.DHBDOF"));
        }

        VirtHostConfigPO po = new VirtHostConfigPO();
        BeanUtils.copyProperties(request, po);
        if (!CollectionUtils.isEmpty(request.getProbeIds())) {
            po.setProbeId(StringUtils.join(request.getProbeIds(), ","));
        } else {
            po.setProbeId("");
        }
        po.setApiUser(request.getApiUserEncrypt());
        po.setApiPassword(request.getApiPasswordEncrypt());
        po.setUpdateTs(Long.valueOf(DateUtil.getTs()));
        if (Objects.nonNull(request.getKvmTls()) && StatusEnum.STATUS0.code() == request.getKvmTls()) {
            po.setClientPrivateKeyFile("");
            po.setClientPublicKeyFile("");
            po.setServerPublicKeyFile("");
        }
        virtHostConfigMapper.updateByPrimaryKeyBySelective(po);

        if (Objects.nonNull(request.getKvmTls()) && StatusEnum.STATUS1.code() == request.getKvmTls()) {
            virtHostConfigUploadFileService.uploadFile(po, file);
        } else {
            virtHostConfigUploadFileService.deleteFile(configPO);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(List<Integer> ids) {
        if (CollectionUtils.isEmpty(ids)) {
            log.error("删除主机任务数据， 前端传了 ID 为 空");
            BusinessException.to(EnumTypeHandleUtils.getMessage("phytopo.correctId"));
        }
        VirtHostConfigQuery configQuery = new VirtHostConfigQuery();
        configQuery.setIds(ids);
        int count = virtHostConfigMapper.countBySelective(configQuery);
        if (count != ids.size()) {
            log.error("修改主机任务状态数据，已经有数据被删除了。");
            BusinessException.to(EnumTypeHandleUtils.getMessage("extract.DHBDOF"));
        }
        //删除服务器上的文件
        List<VirtHostConfigPO> virtHostConfigPOList = virtHostConfigMapper.findVirtHostConfigPOByIds(ids);
        for (VirtHostConfigPO configPO : virtHostConfigPOList) {
            virtHostConfigUploadFileService.deleteFile(configPO);
        }
        virtHostConfigMapper.deleteByPrimaryKey(ids);
        virtHostCollectDataMapper.deleteDataByTaskIds(ids);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateState(VirtHostConfigUpdateStateVo updateStateVo) {
        List<Integer> ids = updateStateVo.getIds();
        if (CollectionUtils.isEmpty(ids)) {
            log.error("修改主机任务状态数据， 前端传了 ID 为 空");
            BusinessException.to(EnumTypeHandleUtils.getMessage("phytopo.correctId"));
        }
        VirtHostConfigQuery configQuery = new VirtHostConfigQuery();
        configQuery.setIds(ids);
        int count = virtHostConfigMapper.countBySelective(configQuery);
        if (count != ids.size()) {
            log.error("修改主机任务状态数据，已经有数据被删除了。");
            BusinessException.to(EnumTypeHandleUtils.getMessage("extract.DHBDOF"));
        }
        VirtHostConfigPO hostConfigPO = new VirtHostConfigPO();
        hostConfigPO.setState(updateStateVo.getState());
        virtHostConfigMapper.updateBySelective(hostConfigPO, configQuery);
    }
}
