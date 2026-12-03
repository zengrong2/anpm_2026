package com.wdkj.plugs.interfacemanager.service.impl;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.annotate.BusinessLocaleHandle;
import com.wdkj.plugs.core.dao.IOrgQueryDao;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.Org;
import com.wdkj.plugs.exception.ParamException;
import com.wdkj.plugs.interfacemanager.dao.InterfaceManagerMapper;
import com.wdkj.plugs.interfacemanager.service.IInterfaceManagerService;
import com.wdkj.plugs.model.bo.InterfaceManagerQuery;
import com.wdkj.plugs.model.po.InterfaceManager;
import com.wdkj.plugs.model.po.SysGether;
import com.wdkj.plugs.model.vo.VExcel;
import com.wdkj.plugs.utils.enu.BusinessFunctionsLanguageType;
import com.wdkj.plugs.utils.enu.LanguageEnum;
import com.wdkj.plugs.utils.excel.ExcelUtils;
import com.wdkj.plugs.utils.ip.IPPoolUtil;
import com.wdkj.plugs.utils.ip.IpVerify;
import com.wdkj.plugs.utils.language.LanguageUnits;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.ResourceUtils;
import org.springframework.web.multipart.MultipartFile;

import jakarta.annotation.Resource;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.*;

import static com.wdkj.plugs.utils.constant.BaseConstant.FIGURE_50;

/**
 * 接口管理业务接口实现
 *
 * @author mzh
 * @date 2022/02/24
 */
@Service
public class InterfaceManagerServiceImpl implements IInterfaceManagerService {
    @Autowired
    private LocaleMessage localeMessage;

    private static Logger logger = LoggerFactory.getLogger(InterfaceManagerServiceImpl.class);
    @Resource
    private InterfaceManagerMapper interfaceManagerMapper;
    @Autowired
    private IOrgQueryDao orgQueryDao;
    @Resource
    private IInterfaceManagerService interfaceManagerService;

    @Override
    @BusinessLocaleHandle(function = BusinessFunctionsLanguageType.INTERFACE_GETHER_MANAGER_QUERY)
    public PageList<InterfaceManager> getList(InterfaceManagerQuery query, List<Integer> orgIds) {
        PageBounds bounds = new PageBounds(query.getPageNo(), query.getPageSize());
        PageList<InterfaceManager> list = interfaceManagerMapper.getList(query, bounds, orgIds);
        if (!CollectionUtils.isEmpty(list)) {
            List<Org> orgs = orgQueryDao.queryAllOrg();
            if (CollectionUtils.isEmpty(orgs)) {
                orgs = new ArrayList<>();
            }
            for (InterfaceManager interfaceManager : list) {
                // 替换用户输入的信息
                interfaceManager.copyAttribute();
                Org org = orgs.stream().filter(o -> o.getId().equals(interfaceManager.getOrgId())).findFirst().orElse(null);
                if (org != null) {
                    interfaceManager.setOrgName(org.getOrgName());
                }
            }
        }

        return list;
    }

    @Override
    @BusinessLocaleHandle(function = BusinessFunctionsLanguageType.INTERFACE_GETHER_MANAGER_QUERY)
    public List<InterfaceManager> getAllList(List<Integer> orgIds, InterfaceManagerQuery query) {
        List<InterfaceManager> allList = interfaceManagerMapper.getAllList(orgIds, query);
        if(CollectionUtils.isEmpty(allList)){
            return Collections.EMPTY_LIST;
        }
        // 替换用户输入的信息
        allList.forEach(interfaceManager -> interfaceManager.copyAttribute());
        return allList;
    }

    @Override
    public void addInterface(InterfaceManager manager) {
        manager.setDeleteFlag(0);
        manager.setStatus("1");
        interfaceManagerMapper.addInterface(manager);
    }

    @Override
    public void updateInterface(InterfaceManager manager) {
        interfaceManagerMapper.updateInterface(manager);
    }

    @Override
    public void deleteInterface(String ids) {
        interfaceManagerMapper.deleteInterface(Arrays.asList(ids.split(",")));
    }

    @Override
    public Boolean checkRepeat(InterfaceManager manager) {
        Integer repeatNum = interfaceManagerMapper.checkRepeat(manager);
        if (repeatNum == 0) {
            return false;
        }
        return true;
    }

    @Override
    public List<String> titleList() {
        List<String> title = new ArrayList<>();
        title.add(localeMessage.getMessage("deviceDiscover.DeviceName"));
        title.add(localeMessage.getMessage("deviceDiscover.deviceIp"));
//        title.add("接口名称");
//        title.add("接口状态");
        title.add(localeMessage.getMessage("interfaceManager.InterfaceIP"));
//        title.add("类型");
//        title.add("入带宽");
//        title.add("出带宽");
        title.add(localeMessage.getMessage("interfaceManager.MappingDialTest"));
        title.add(localeMessage.getMessage("alarmDegradationPath.state"));
        return title;
    }

    @Override
    public String getTemplateFileName() {
        LanguageEnum localeEnum = LanguageUnits.getDefaultLocaleEnum();
        if (LanguageEnum.ENGLISH.equals(localeEnum)) {
            return "fileTemplate/interfaceManager_en.xlsx";
        }
        return "fileTemplate/interfaceManager.xlsx";


    }

    @Override
    public void startUseInterface(String ids) {
        interfaceManagerMapper.startUseInterface(Arrays.asList(ids.split(",")));
    }

    @Override
    public void stopUseInterface(String ids) {
        interfaceManagerMapper.stoptUseInterface(Arrays.asList(ids.split(",")));
    }

    @Override
    public List<List<Object>> getExcleList(MultipartFile file) throws IOException {
        if (file == null) {
            throw new ParamException(localeMessage.getMessage("backup.NoFileUploaded"));
        }
        InputStream inputStream = file.getInputStream();
        return ExcelUtils.readXlsxFirstSheet(inputStream);
    }

    @Override
    public boolean checkTitleList(List<Object> titleList) throws IOException {
        List<String> titleTemplateList = getTitleList();

        if (titleList == null || titleList.size() == 0) {
            throw new ParamException(localeMessage.getMessage("deviceDiscover.THINF"));
        }
        if (titleTemplateList == null || titleTemplateList.size() == 0) {
            throw new ParamException(localeMessage.getMessage("deviceDiscover.NMTF"));
        }
        if (titleList.size() != titleTemplateList.size()) {
            throw new ParamException(localeMessage.getMessage("deviceDiscover.NMTF"));
        }

        for (int i = 0; i < titleTemplateList.size(); i++) {
            if (titleList.get(i) == null || !titleTemplateList.get(i).equals(String.valueOf(titleList.get(i)))) {
                return false;
            }
        }

        return true;
    }

    @Override
    public List<List<Object>> makeUp(List<Object> title, List<List<Object>> excelList) {
        for (int i = 0; i < excelList.size(); i++) {
            List<Object> list = excelList.get(i);
            excelList.set(i, null);
            //补全数组长度
            while (list.size() < title.size()) {
                list.add("");
            }
            //设置为null数据
            for (int j = 0; j < list.size(); j++) {
                Object obj = list.get(j);
                if (obj == null) {
                    list.set(j, "");
                } else {
                    list.set(j, replaceBlank(String.valueOf(obj)));
                }
                if (StringUtils.isNotEmpty(String.valueOf(obj)) && excelList.get(i) == null) {  //清空空数据
                    excelList.set(i, list);
                }
            }
        }
        excelList.removeAll(Collections.singleton(null));
        return excelList;
    }

    @Override
    public VExcel checkdataList(List<Object> title, List<List<Object>> excelList, String probeId) {
        title.add(localeMessage.getMessage("deviceDiscover.ErrorMessage"));
        VExcel excelPojo = new VExcel();
        List<List<Object>> repeatVoList = new LinkedList<>();
        List<List<Object>> completeList = new LinkedList<>();
        List<String> duplicateData = new LinkedList<>();
        for (List<Object> list : excelList) {
            // 判断数据不能为空
            List<Object> checkdata = checkdata(title, list);
            if (checkdata == null) {
                repeatVoList.add(list);
            } else {
                // 根据 接口IP和采集器的ID 去重
                String key = probeId + "_" + list.get(3).toString();
                if (duplicateData.contains(key)) {
                    list.add("[" + title.get(3) + "]" + list.get(3).toString() + localeMessage.getMessage("interfaceManager.DIAR"));
                    repeatVoList.add(list);
                    continue;
                }
                duplicateData.add(key);
                completeList.add(checkdata);
            }
        }
        excelPojo.setExcleList(completeList);
        excelPojo.setRepeatVoList(repeatVoList);
        return excelPojo;
    }

    @Override
    public void checkRepeat(VExcel excelPojo, String probeId, Integer orgId) {
        List<List<Object>> excleList = excelPojo.getExcleList();
        //验证后可以新增集合
        List<List<Object>> addList = new LinkedList<>();
        //验证重复数据新增集合
        List<List<Object>> repeatList = excelPojo.getRepeatVoList();
        InterfaceManager manager = new InterfaceManager();
        excleList.stream().forEach(row -> {
            manager.setProbeId(probeId);
            manager.setOrgId(orgId);
            manager.setInterfaceIp(row.get(3).toString());
            // ipv6 简写模式
            if (StringUtils.isNotBlank(manager.getInterfaceIp())) {
                manager.setInterfaceIp(IpVerify.getShortIPv6(manager.getInterfaceIp()));
            }
            Boolean repeat = checkRepeat(manager);
            if (repeat) {
                row.add(localeMessage.getMessage("interfaceManager.TIIAEPCAIA"));
                repeatList.add(row);
            } else {
                addList.add(row);
            }
        });
        excelPojo.setExcleList(addList);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void excelAdds(List<List<Object>> excleList, InterfaceManager manager) {
        manager.setDeleteFlag(0);
        excleList.forEach(row -> {
            manager.setDeviceName(row.get(1).toString());
            manager.setDeviceIp(row.get(2).toString());
            manager.setInterfaceIp(row.get(3).toString());
            // 复制用户输入的值
            manager.copyAttributeToShow();
            // ipv6 简写
            if (StringUtils.isNotBlank(manager.getDeviceIp())) {
                manager.setDeviceIp(IpVerify.getShortIPv6(manager.getDeviceIp()));
            }
            if (StringUtils.isNotBlank(manager.getInterfaceIp())) {
                manager.setInterfaceIp(IpVerify.getShortIPv6(manager.getInterfaceIp()));
            }
            interfaceManagerService.addInterface(manager);
        });
    }


    @Override
    public InterfaceManager getOne(Integer id) {
        return interfaceManagerMapper.getById(id);
    }

    @Override
    public List<SysGether> findSysGether() {
        return interfaceManagerMapper.findSysGether();
    }

    @Override
    public Integer verifyUnique(InterfaceManager interfaceManager) {
        String[] probeIds = interfaceManager.getProbeId().split(",");
        if (probeIds != null && probeIds.length > 0 && StringUtils.isNotEmpty(interfaceManager.getInterfaceIp())) {
            return interfaceManagerMapper.verifyUnique(probeIds, interfaceManager.getInterfaceIp(), interfaceManager.getId());
        }
        return 0;
    }

    @Override
    public List<String> getTitleList() throws IOException {
        List<List<Object>> excelTemplate = getTemplateList();
        List<String> title = new ArrayList<>();
        for (Object obj : excelTemplate.get(1)) {
            title.add(String.valueOf(obj));
        }
        return title;
    }


    private List<List<Object>> getTemplateList() throws IOException {
        String filename = getTemplateFileName();
        File file = null;
        try {
            file = ResourceUtils.getFile(ResourceUtils.CLASSPATH_URL_PREFIX + filename);
        } catch (Exception e) {
            logger.error("GetResource[ClassPathResource] interfaceManager.xlsx  Error={}", e.getMessage());
        }
        if (file == null) {
            String path = System.getProperty("user.dir") + File.separator + filename;
            file = new File(path);
        }
        InputStream is = new FileInputStream(file);
        return ExcelUtils.readXlsxFirstSheet(is);

    }

    public static String replaceBlank(String str) {
        String dest = str;
        if (str != null) {
//            Matcher m = P1.matcher(str);
//            dest = m.replaceAll("");
        }
        return dest;
    }

    public List<Object> checkdata(List<Object> title, List<Object> data) {

        Object obj = data.get(0);
        if (obj == null || "".equals(String.valueOf(obj))) {
            data.add("[" + title.get(0) + localeMessage.getMessage("interfaceManager.ItemCannotBe"));
            return null;
        }

        obj = data.get(1);
        if (obj == null || "".equals(String.valueOf(obj))) {
            data.add("[" + title.get(1) + localeMessage.getMessage("interfaceManager.ItemCannotBe"));
            return null;
        } else if (String.valueOf(obj).length() > FIGURE_50) {
            data.add("[" + title.get(1) + localeMessage.getMessage("interfaceManager.TLOTICBGT5C"));
            return null;
        }


//        obj = data.get(2);
//        if (obj == null || "".equals(String.valueOf(obj))) {
//            data.add("[" + title.get(2) + "]项不能为空！");
//            return null;
//        } else if (!isIp(String.valueOf(obj))) {
//            data.add("[" + title.get(2) + "]数据不合法！");
//            return null;
//        }


        obj = data.get(3);
        if (obj == null || "".equals(String.valueOf(obj))) {
            data.add("[" + title.get(3) + localeMessage.getMessage("interfaceManager.ItemCannotBe"));
            return null;
        }
        else if (!isIp(String.valueOf(obj))) {
            data.add("[" + title.get(3) + localeMessage.getMessage("interfaceManager.TheDataIsIllegal"));
            return null;
        }

        return data;
    }


    public static boolean isIp(String ip) {
        return IPPoolUtil.isIp(ip);
    }
}
