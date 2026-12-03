package com.wdkj.plugs.iconManage.service.impl;


import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.bean.ResultCk;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.*;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.ILanguageConfigService;
import com.wdkj.plugs.core.service.InternationalizationControlService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.exception.ParamException;
import com.wdkj.plugs.exception.ServiceException;
import com.wdkj.plugs.iconManage.dao.mysql.IconManageDao;
import com.wdkj.plugs.iconManage.service.IIconManageService;

import com.wdkj.plugs.model.bo.IconManageQuery;
import com.wdkj.plugs.model.bo.LegalResourcePoolQuery;
import com.wdkj.plugs.model.po.IconManage;
import com.wdkj.plugs.model.po.IconManageConfigure;
import com.wdkj.plugs.model.po.IconManageFixedType;
import com.wdkj.plugs.model.po.LegalResourcePool;
import com.wdkj.plugs.model.po.device.DeviceType;
import com.wdkj.plugs.model.vo.*;
import com.wdkj.plugs.utils.check.CheckUtil;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.enu.IconManageConfigureStatusEnum;
import com.wdkj.plugs.utils.enu.IconManageConfigureTypeEnum;
import com.wdkj.plugs.utils.enu.LanguageEnum;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.ip.IPPoolUtil;
import com.wdkj.plugs.utils.language.LanguageUnits;
import com.wdkj.plugs.utils.servlet.ServletUtils;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import org.springframework.web.util.WebUtils;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import java.util.*;
import java.util.stream.Collectors;


/**
 * @author xiewenjie
 * @date 2022/5/25
 */
@Service
public class IconManageServiceImpl implements IIconManageService {

	@Autowired
	private LocaleMessage localeMessage;

	private static Logger logger = LoggerFactory.getLogger(IconManageServiceImpl.class);

	@Autowired
	private IconManageDao iconManageDao;

	@Resource
	private ILanguageConfigService languageConfigService;

	private static final Integer[] typeStatusArr = {0, 1, 2, 3};

	@Override
	public PageList<IconManageVo> getPageList(IconManageQuery iconManageQuery) {
		PageBounds pageBounds = new PageBounds(iconManageQuery.getPageNo(), iconManageQuery.getPageSize());
		PageList<IconManageVo> pageList = iconManageDao.getPageList(iconManageQuery, pageBounds);
		if(!CollectionUtils.isEmpty(pageList)){
		    // 英文国际化
			if (LanguageEnum.ENGLISH.equals(LanguageUnits.getDefaultLocaleEnum())) {
				pageList.stream().filter(iconManageVo -> {
					return Objects.nonNull(iconManageVo.getDefaultStatus()) && iconManageVo.getDefaultStatus() == 1;
				}).forEach(iconManageVo -> {
					if(StringUtils.isNotBlank(iconManageVo.getFnKey())) {
						iconManageVo.setName(
								languageConfigService.getMessage(iconManageVo.getFnKey(), LanguageUnits.getDefaultLocaleEnum()));
					}
				});
			}
		}

		return pageList;
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public Result<?> insert(IconManage iconManage) {
		List<Integer> iconManageIds = iconManageDao.findIconManagIdeByName(iconManage.getName(),iconManage.getType());
		if(!CollectionUtils.isEmpty(iconManageIds)){
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("iconmanage.nameIsNotExist"));
		}
		if(1 == iconManage.getCopyStatus()){
			List<IconManageConfigure> iconManageConfigures = iconManageDao.findIconManageConfigureByIconManageId(iconManage.getId());
			IconManageVo iconManageVo = iconManageDao.getIconManageVoDetailById(iconManage.getId());
			iconManage.setId(null);
			iconManage.setCreateTime(new Date());
			iconManage.setModifyTime(new Date());
			if(null != iconManageVo){
				iconManage.setNormalLineColor(iconManageVo.getNormalLineColor());
				iconManage.setBreakLineColor(iconManageVo.getBreakLineColor());
				iconManage.setDegradationLineColor(iconManageVo.getDegradationLineColor());
				iconManage.setUnknownLineColor(iconManageVo.getUnknownLineColor());
			}
			iconManageDao.insert(iconManage);
			for (IconManageConfigure iconManageConfigure:iconManageConfigures) {
				iconManageConfigure.setId(null);
				iconManageConfigure.setIconManageId(iconManage.getId());
				iconManageConfigure.setCreateTime(new Date());
				iconManageDao.insertIconManageConfigure(iconManageConfigure);
			}
		}else{
			iconManage.setCreateTime(new Date());
			iconManage.setModifyTime(new Date());
			iconManageDao.insert(iconManage);
		}
		LogContent data = new LogContent();
		data.setId(iconManage.getId() != null ? String.valueOf(iconManage.getId()) : "");
		return new Result<>(MessageEnum.SUCCESS_ADD, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public Result<?> update(IconManage iconManage) {
		IconManageVo iconManageVo = iconManageDao.getIconManageVoDetailById(iconManage.getId());
		if(null == iconManageVo){
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("iconmanage.dataIsNotExist"));
		}
		List<Integer> iconManageIds = iconManageDao.findIconManagIdeByName(iconManage.getName(),iconManage.getType());
		if(!CollectionUtils.isEmpty(iconManageIds)){
			iconManageIds = iconManageIds.stream().filter(id->!(String.valueOf(iconManage.getId())).equals(String.valueOf(id))).collect(Collectors.toList());
			if(!CollectionUtils.isEmpty(iconManageIds)){
				return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("iconmanage.nameIsNotExist"));
			}
		}

		iconManage.setModifyTime(new Date());
		// 更新数据
		iconManageDao.updateByPrimaryKey(iconManage);
		LogContent data = new LogContent();
		data.setId(iconManage.getId() != null ? String.valueOf(iconManage.getId()) : "");
		return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
	}

	/**
	 * 详情
	 * @param id
	 * @return
	 */
	@Override
	public IconManageVo getIconManageVoDetailById(Integer id) {
		IconManageVo iconManageVo = iconManageDao.getIconManageVoDetailById(id);
		// 英文国际化
		if (LanguageEnum.ENGLISH.equals(LanguageUnits.getDefaultLocaleEnum())) {
			if(Objects.nonNull(iconManageVo.getDefaultStatus()) && iconManageVo.getDefaultStatus() == 1){
				if(StringUtils.isNotBlank(iconManageVo.getFnKey())) {
					iconManageVo.setName(languageConfigService.getMessage(iconManageVo.getFnKey(), LanguageUnits.getDefaultLocaleEnum()));
				}
			}
		}
		return iconManageVo;
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public Result<?> delete(String idsStr) {
		List<Integer> idsList = Arrays.asList(idsStr.split(",")).stream().map(id->Integer.parseInt(id)).collect(Collectors.toList());
		int groupSize = 1000; // 每个组的最大大小1000
		List<List<Integer>> idsGroups = new ArrayList<>();
		if(idsList.size() > groupSize){
			for (int i = 0; i < idsList.size(); i += groupSize) {
				List<Integer> group = idsList.stream()
						.skip(i)
						.limit(groupSize)
						.collect(Collectors.toList());
				idsGroups.add(group);
			}
			for (List<Integer> ids : idsGroups) {
				iconManageDao.deleteByIds(ids);
				iconManageDao.deleteIconManageConfigureByIconManageIds(ids);
			}
		}else{
			iconManageDao.deleteByIds(idsList);
			iconManageDao.deleteIconManageConfigureByIconManageIds(idsList);
		}
		LogContent data = new LogContent();
		data.setId(idsStr);
		return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public Result<?> deleteIconManageConfigureById(Integer iconManageConfigureId) {
		iconManageDao.deleteIconManageConfigureByIconManageConfigureId(iconManageConfigureId);
		LogContent data = new LogContent();
		data.setId(String.valueOf(iconManageConfigureId));
		return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
	}


	@Override
	@Transactional(rollbackFor = Exception.class)
	public Result<?> deleteIconManageConfigureByIconManageConfigureId(Integer iconManageConfigureId) {
		iconManageDao.deleteIconManageConfigureByIconManageConfigureId(iconManageConfigureId);
		LogContent data = new LogContent();
		data.setId(String.valueOf(iconManageConfigureId));
		return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
	}

	@Override
	public List<IconManageVo> findIconManageVoByType(Integer type,Integer currentSkin) {
		if(null == currentSkin){
			currentSkin = 1;
		}
		List<IconManageVo> list = iconManageDao.findIconManageVoByType(type,currentSkin);
		if(!CollectionUtils.isEmpty(list)){
			// 英文国际化
			if (LanguageEnum.ENGLISH.equals(LanguageUnits.getDefaultLocaleEnum())) {
				list.stream().filter(iconManageVo -> {
					return Objects.nonNull(iconManageVo.getDefaultStatus()) && iconManageVo.getDefaultStatus() == 1;
				}).forEach(iconManageVo -> {
					if(StringUtils.isNotBlank(iconManageVo.getFnKey())) {
						iconManageVo.setName(
								languageConfigService.getMessage(iconManageVo.getFnKey(), LanguageUnits.getDefaultLocaleEnum()));
					}
				});
			}
		}
		return list;
	}

	@Override
	public IconManageVo getUseStatusIconManageVoByType(Integer type,Integer currentSkin) {
		IconManageVo iconManageVo = iconManageDao.getUseStatusIconManageVoByType(type,currentSkin);
		return iconManageVo;
	}

	@Override
	public IconManageConfigureVo getIconManageConfigureVoByIconManageId(Integer id,String keywords) {
		IconManageVo iconManageVo = iconManageDao.getIconManageVoDetailById(id);
		if(null == iconManageVo){
			return null;
		}
		IconManageConfigureVo iconManageConfigureVo = new IconManageConfigureVo();
		List<IconManageConfigureVoDeviceTypeVo> iconManageConfigureVoTypeVos = new ArrayList<>();
		List<Integer> typeStatus = new ArrayList<>(Arrays.asList(typeStatusArr));
		iconManageConfigureVo.setIconManageId(id);
		List<IconManageConfigure> iconManageConfigureList = iconManageDao.findIconManageConfigureByIconManageId(id);
		Map<Integer, List<IconManageConfigureVoDeviceTypeStatusVo>> iconManageConfigureVoDeviceTypeStatusVoMap = new HashMap<>();//设备类型map,key值设备类型id
		Map<Integer, List<IconManageConfigureVoDeviceTypeStatusVo>> iconManageConfigureVoFixedTypeOneStatusVoMap = new HashMap<>();//固定类型-路径拓扑图标map,key值固定类型id
		Map<Integer, List<IconManageConfigureVoDeviceTypeStatusVo>> iconManageConfigureVoFixedTypeTwoStatusVoMap = new HashMap<>();//固定类型-路径图标map,key值固定类型id
		//分类处理设备类型map和固定类型map集合
		handleIconManageConfigureVoTypeStatusVoMap(iconManageConfigureList, iconManageConfigureVoDeviceTypeStatusVoMap, iconManageConfigureVoFixedTypeOneStatusVoMap,iconManageConfigureVoFixedTypeTwoStatusVoMap);
		if(0 == iconManageVo.getType()){//路径拓扑图标
			//处理固定类型-路径拓扑图标
			List<IconManageFixedType> fixedTypes = iconManageDao.findIconManageFixedType(0,keywords);//设备类型
			// 英文国际化配置
			if (LanguageEnum.ENGLISH.equals(LanguageUnits.getDefaultLocaleEnum())) {
				for (IconManageFixedType fixedType : fixedTypes) {
					if(StringUtils.isNotBlank(fixedType.getFnKey())) {
						fixedType.setName(languageConfigService.getMessage(fixedType.getFnKey(), LanguageUnits.getDefaultLocaleEnum()));
					}
				}
			}
			handleIconManageFixedType(iconManageConfigureVoTypeVos, typeStatus, fixedTypes, iconManageConfigureVoFixedTypeOneStatusVoMap,1);
		}else if(2 == iconManageVo.getType()){//路径图标
			//处理固定类型-路径拓扑图标
			List<IconManageFixedType> fixedTypes = iconManageDao.findIconManageFixedType(1,keywords);//设备类型
			// 英文国际化配置
			if (LanguageEnum.ENGLISH.equals(LanguageUnits.getDefaultLocaleEnum())) {
				for (IconManageFixedType fixedType : fixedTypes) {
					if(StringUtils.isNotBlank(fixedType.getFnKey())){
						fixedType.setName(languageConfigService.getMessage(fixedType.getFnKey() ,LanguageUnits.getDefaultLocaleEnum() ));
					}
				}
			}
			handleIconManageFixedType(iconManageConfigureVoTypeVos, typeStatus, fixedTypes, iconManageConfigureVoFixedTypeTwoStatusVoMap,2);
		}
		//处理设备类型
		List<DeviceType> deviceTypes = iconManageDao.findDeviceType(keywords);//设备类型
        // 英文国际化配置
		if (LanguageEnum.ENGLISH.equals(LanguageUnits.getDefaultLocaleEnum())) {
            for (DeviceType deviceType : deviceTypes) {
					deviceType.setName(languageConfigService.getDeviceTypeMessage(deviceType.getId(), LanguageUnits.getDefaultLocaleEnum()));
            }
		}
		handleIconManageDeviceType(iconManageConfigureVoTypeVos, typeStatus, deviceTypes, iconManageConfigureVoDeviceTypeStatusVoMap);
		//把所有的类型设置到类型集合中
		iconManageConfigureVo.setDeviceTypes(iconManageConfigureVoTypeVos);
		return iconManageConfigureVo;
	}


	@Override
	public InUseIconManageVo findInUseIconManageConfigureVoByType(Integer type,Integer currentSkin) {
		if(null == currentSkin){
			currentSkin = 1;
		}
		InUseIconManageVo inUseIconManageVo = new InUseIconManageVo();
		IconManageVo inUserIconManageVo = iconManageDao.getUseStatusIconManageVoByType(type,currentSkin);
		IconManageVo defaultIconManageVo = iconManageDao.getDefaultStatusIconManageVoByType(type,currentSkin);
		List<InUseIconManageConfigureVo> resIconManageConfigureVoTypeVos = new ArrayList<>();
		// 排序map
		Map<String,InUseIconManageConfigureVo> inUseIconManageConfigureVoMapOne = new LinkedHashMap<>();
		Map<String,InUseIconManageConfigureVo> inUseIconManageConfigureVoMapTwo = new LinkedHashMap<>();
		List<Integer> typeStatus = new ArrayList<>(Arrays.asList(typeStatusArr));
		if(null != defaultIconManageVo){
			handleInUseIconManageConfigureVoMap(defaultIconManageVo, inUseIconManageConfigureVoMapOne, typeStatus, defaultIconManageVo.getType());
			inUseIconManageVo.setNormalLineColor(defaultIconManageVo.getNormalLineColor());
			inUseIconManageVo.setBreakLineColor(defaultIconManageVo.getBreakLineColor());
			inUseIconManageVo.setDegradationLineColor(defaultIconManageVo.getDegradationLineColor());
			inUseIconManageVo.setUnknownLineColor(defaultIconManageVo.getUnknownLineColor());
		}
		List<IconManageConfigure> unknownIconManageConfigureList = new ArrayList<>();
		if(IconManageConfigureStatusEnum.TYPE1.code() == type){//物理拓扑 图标样式展示 没有图标则显示未知，先查询使用图标，比如：图标1，配置了设备类型：pc终端，pc终端有图标则使用该图标，没有则查询内置的pc终端是否存在图标，有则使用内置pc终端图标，没有则使用未知
			//iconManageId=2内置物理图标 deviceTypeId=5内置物理图标未知  nodeType=0节点设备类型
			if(null != inUserIconManageVo){
				List<IconManageConfigure> useUnknownIconManageConfigureListRes = iconManageDao.findIconManageConfigureByIconManageIdAndDeviceTypeIdAndNodeType(inUserIconManageVo.getId(),5,0);
				if(!CollectionUtils.isEmpty(useUnknownIconManageConfigureListRes)){
					unknownIconManageConfigureList.addAll(useUnknownIconManageConfigureListRes);
				}else{
					List<IconManageConfigure> defaultUnknownIconManageConfigureListRes = iconManageDao.findIconManageConfigureByIconManageIdAndDeviceTypeIdAndNodeType(defaultIconManageVo.getId(),5,0);
					if(!CollectionUtils.isEmpty(defaultUnknownIconManageConfigureListRes)){
						unknownIconManageConfigureList.addAll(defaultUnknownIconManageConfigureListRes);
					}
				}
			}else{
				List<IconManageConfigure> defaultUnknownIconManageConfigureListRes = iconManageDao.findIconManageConfigureByIconManageIdAndDeviceTypeIdAndNodeType(defaultIconManageVo.getId(),5,0);
				if(!CollectionUtils.isEmpty(defaultUnknownIconManageConfigureListRes)){
					unknownIconManageConfigureList.addAll(defaultUnknownIconManageConfigureListRes);
				}
			}
		}
		if(null != inUserIconManageVo && defaultIconManageVo.getId() != inUserIconManageVo.getId()){
			handleInUseIconManageNotDefaultIconManage(type, inUseIconManageVo, inUserIconManageVo, defaultIconManageVo, resIconManageConfigureVoTypeVos, inUseIconManageConfigureVoMapOne, inUseIconManageConfigureVoMapTwo, typeStatus, unknownIconManageConfigureList);
		}else{
			handleInUseIconManageSameDefaultIconManage(type, resIconManageConfigureVoTypeVos, inUseIconManageConfigureVoMapOne, unknownIconManageConfigureList);
		}
		if(IconManageConfigureTypeEnum.TYPE1.code() != type){
			List<InUseIconManageConfigureVo> resFinalIconManageConfigureVoTypeVos = new ArrayList<>();
			List<InUseIconManageConfigureVo> deviceTypeIconManageConfigures = new ArrayList<>();
			for (InUseIconManageConfigureVo inUseIconManageConfigureVo:resIconManageConfigureVoTypeVos) {
				if(IconManageConfigureTypeEnum.TYPE1.code() == inUseIconManageConfigureVo.getNodeType()){
					deviceTypeIconManageConfigures.add(inUseIconManageConfigureVo);
				}else{
					resFinalIconManageConfigureVoTypeVos.add(inUseIconManageConfigureVo);
				}
			}
			inUseIconManageVo.setInUseIconManageConfigures(resFinalIconManageConfigureVoTypeVos);
			inUseIconManageVo.setDeviceTypeIconManageConfigures(deviceTypeIconManageConfigures);
			return inUseIconManageVo;
		}
		inUseIconManageVo.setInUseIconManageConfigures(resIconManageConfigureVoTypeVos);
		return inUseIconManageVo;
	}

	/**
	 * 使用的图标就是内置图标
	 * @param type
	 * @param resIconManageConfigureVoTypeVos
	 * @param inUseIconManageConfigureVoMapOne
	 * @param unknownIconManageConfigureList
	 */
	private void handleInUseIconManageSameDefaultIconManage(Integer type, List<InUseIconManageConfigureVo> resIconManageConfigureVoTypeVos, Map<String, InUseIconManageConfigureVo> inUseIconManageConfigureVoMapOne, List<IconManageConfigure> unknownIconManageConfigureList) {
		if(IconManageConfigureStatusEnum.TYPE1.code() == type){
			//物理拓扑 图标样式展示 没有图标则显示未知，先查询使用图标，比如：图标1，配置了设备类型：pc终端，pc终端有图标则使用该图标，没有则查询内置的pc终端是否存在图标，有则使用内置pc终端图标，没有则使用未知
			for (Map.Entry<String, InUseIconManageConfigureVo> inUse : inUseIconManageConfigureVoMapOne.entrySet()) {
				InUseIconManageConfigureVo inUseIconManageConfigureVo = inUse.getValue();
				List<IconManageConfigureVoDeviceTypeStatusVo> iconManageConfigureVoDeviceTypeStatusVos = inUseIconManageConfigureVo.getTypes();
				for (IconManageConfigureVoDeviceTypeStatusVo iconManageConfigureVoDeviceTypeStatusVo:iconManageConfigureVoDeviceTypeStatusVos) {
					if(null == iconManageConfigureVoDeviceTypeStatusVo.getImage()){
						for (IconManageConfigure iconManageConfigure:unknownIconManageConfigureList) {
							if(iconManageConfigureVoDeviceTypeStatusVo.getType() == iconManageConfigure.getType()){
								iconManageConfigureVoDeviceTypeStatusVo.setImage(iconManageConfigure.getImage());
							}
						}
					}
				}
				IconManageConfigureVoDeviceTypeStatusVo result = iconManageConfigureVoDeviceTypeStatusVos.stream()
						.filter(obj -> obj.getImage() != null)
						.min(Comparator.comparingInt(IconManageConfigureVoDeviceTypeStatusVo::getType))
						.orElse(null);
				if (result != null) {
					inUseIconManageConfigureVo.setShowImage(result.getImage());
				}
				resIconManageConfigureVoTypeVos.add(inUseIconManageConfigureVo);
			}
		}else{
			for (Map.Entry<String, InUseIconManageConfigureVo> inUse : inUseIconManageConfigureVoMapOne.entrySet()) {
				InUseIconManageConfigureVo inUseIconManageConfigureVo = inUse.getValue();
				List<IconManageConfigureVoDeviceTypeStatusVo> iconManageConfigureVoDeviceTypeStatusVos = inUseIconManageConfigureVo.getTypes();
				IconManageConfigureVoDeviceTypeStatusVo result = iconManageConfigureVoDeviceTypeStatusVos.stream()
						.filter(obj -> obj.getImage() != null)
						.min(Comparator.comparingInt(IconManageConfigureVoDeviceTypeStatusVo::getType))
						.orElse(null);
				if (result != null) {
					inUseIconManageConfigureVo.setShowImage(result.getImage());
				}
				resIconManageConfigureVoTypeVos.add(inUseIconManageConfigureVo);
			}
		}
	}

	/**
	 * 使用图标不是内置图标
	 * @param type
	 * @param inUseIconManageVo
	 * @param inUserIconManageVo
	 * @param defaultIconManageVo
	 * @param resIconManageConfigureVoTypeVos
	 * @param inUseIconManageConfigureVoMapOne
	 * @param inUseIconManageConfigureVoMapTwo
	 * @param typeStatus
	 * @param unknownIconManageConfigureList
	 */
	private void handleInUseIconManageNotDefaultIconManage(Integer type, InUseIconManageVo inUseIconManageVo, IconManageVo inUserIconManageVo, IconManageVo defaultIconManageVo, List<InUseIconManageConfigureVo> resIconManageConfigureVoTypeVos, Map<String, InUseIconManageConfigureVo> inUseIconManageConfigureVoMapOne, Map<String, InUseIconManageConfigureVo> inUseIconManageConfigureVoMapTwo, List<Integer> typeStatus, List<IconManageConfigure> unknownIconManageConfigureList) {
		handleInUseIconManageConfigureVoMap(inUserIconManageVo, inUseIconManageConfigureVoMapTwo, typeStatus, defaultIconManageVo.getType());
		for (Map.Entry<String, InUseIconManageConfigureVo> inUse : inUseIconManageConfigureVoMapOne.entrySet()) {
			InUseIconManageConfigureVo inUseIconManageConfigureVoOne = inUse.getValue();
			List<IconManageConfigureVoDeviceTypeStatusVo> onetTypes = inUseIconManageConfigureVoOne.getTypes();
			InUseIconManageConfigureVo inUseIconManageConfigureVoTwo = inUseIconManageConfigureVoMapTwo.get(inUse.getKey());
			if(null != inUseIconManageConfigureVoTwo){
				List<IconManageConfigureVoDeviceTypeStatusVo> twoTypes = inUseIconManageConfigureVoTwo.getTypes();
				for (IconManageConfigureVoDeviceTypeStatusVo onetType:onetTypes) {
					for (IconManageConfigureVoDeviceTypeStatusVo twoType:twoTypes) {
						if(onetType.getType() == twoType.getType()){
							if(null != twoType.getImage()){
								onetType.setImage(twoType.getImage());
							}
							//处理物理拓扑 图标样式展示 没有图标则显示未知，先查询使用图标，比如：图标1，配置了设备类型：pc终端，pc终端有图标则使用该图标，没有则查询内置的pc终端是否存在图标，有则使用内置pc终端图标，没有则使用未知
							if(IconManageConfigureStatusEnum.TYPE1.code() == type) {
								if(null == onetType.getImage()){
									for (IconManageConfigure iconManageConfigure:unknownIconManageConfigureList) {
										if(twoType.getType() == iconManageConfigure.getType()){
											onetType.setImage(iconManageConfigure.getImage());
										}
									}
								}
							}
							break;
						}
					}
				}
			}
			IconManageConfigureVoDeviceTypeStatusVo result = onetTypes.stream()
					.filter(obj -> obj.getImage() != null)
					.min(Comparator.comparingInt(IconManageConfigureVoDeviceTypeStatusVo::getType))
					.orElse(null);
			if (result != null) {
				inUseIconManageConfigureVoOne.setShowImage(result.getImage());
			}
			resIconManageConfigureVoTypeVos.add(inUseIconManageConfigureVoOne);
		}
		inUseIconManageVo.setNormalLineColor(StringUtils.isNotBlank(inUserIconManageVo.getNormalLineColor()) ? inUserIconManageVo.getNormalLineColor():inUseIconManageVo.getNormalLineColor());
		inUseIconManageVo.setBreakLineColor(StringUtils.isNotBlank(inUserIconManageVo.getBreakLineColor()) ? inUserIconManageVo.getBreakLineColor():inUseIconManageVo.getBreakLineColor());
		inUseIconManageVo.setDegradationLineColor(StringUtils.isNotBlank(inUserIconManageVo.getDegradationLineColor()) ? inUserIconManageVo.getDegradationLineColor():inUseIconManageVo.getDegradationLineColor());
		inUseIconManageVo.setUnknownLineColor(StringUtils.isNotBlank(inUserIconManageVo.getUnknownLineColor()) ? inUserIconManageVo.getUnknownLineColor():inUseIconManageVo.getUnknownLineColor());
	}

	/**
	 *
	 * @param defaultIconManageVo
	 * @param inUseIconManageConfigureVoMapOne
	 * @param typeStatus
	 * @param type2
	 */
	private void handleInUseIconManageConfigureVoMap(IconManageVo defaultIconManageVo, Map<String, InUseIconManageConfigureVo> inUseIconManageConfigureVoMapOne, List<Integer> typeStatus, Integer type2) {
		Map<Integer, List<IconManageConfigureVoDeviceTypeStatusVo>> iconManageConfigureVoDeviceTypeStatusVoMap = new HashMap<>();//设备类型map,key值设备类型id
		Map<Integer, List<IconManageConfigureVoDeviceTypeStatusVo>> iconManageConfigureVoFixedTypeOneStatusVoMap = new HashMap<>();//固定类型-路径拓扑图标map,key值固定类型id
		Map<Integer, List<IconManageConfigureVoDeviceTypeStatusVo>> iconManageConfigureVoFixedTypeTwoStatusVoMap = new HashMap<>();//固定类型-路径图标map,key值固定类型id
		List<IconManageConfigure> iconManageConfigureList = iconManageDao.findIconManageConfigureByIconManageId(defaultIconManageVo.getId());
		if (!CollectionUtils.isEmpty(iconManageConfigureList)) {
			//分类处理设备类型map和固定类型map集合
			handleIconManageConfigureVoTypeStatusVoMap(iconManageConfigureList, iconManageConfigureVoDeviceTypeStatusVoMap, iconManageConfigureVoFixedTypeOneStatusVoMap, iconManageConfigureVoFixedTypeTwoStatusVoMap);
		}
		if (0 == type2) {//路径拓扑图标
			/**
			 * 处理固定类型-路径拓扑图标
			 * 路径拓扑 图标样式展示  没有图标则不展示
			 */
			List<IconManageFixedType> fixedTypes = iconManageDao.findIconManageFixedType(0, null);//设备类型
			// 英文国际化配置
			if (LanguageEnum.ENGLISH.equals(LanguageUnits.getDefaultLocaleEnum())) {
				for (IconManageFixedType iconManageFixedType : fixedTypes) {
					if(StringUtils.isNotBlank(iconManageFixedType.getFnKey())) {
						iconManageFixedType.setName(languageConfigService.getMessage(iconManageFixedType.getFnKey(), LanguageUnits.getDefaultLocaleEnum()));
					}
				}
			}
			handleInUseIconManageFixedType(inUseIconManageConfigureVoMapOne, typeStatus, fixedTypes, iconManageConfigureVoFixedTypeOneStatusVoMap, IconManageConfigureTypeEnum.lable(IconManageConfigureTypeEnum.TYPE0.code()),IconManageConfigureTypeEnum.TYPE0.code());
			//处理设备类型
			List<DeviceType> deviceTypes = iconManageDao.findDeviceType(null);//设备类型
			// 英文国际化配置
			if (LanguageEnum.ENGLISH.equals(LanguageUnits.getDefaultLocaleEnum())) {
				for (DeviceType deviceType : deviceTypes) {
					if(StringUtils.isNotBlank(deviceType.getFnKey())) {
						deviceType.setName(languageConfigService.getMessage(deviceType.getFnKey(), LanguageUnits.getDefaultLocaleEnum()));
					}
				}
			}
			handleInUseIconManageDeviceType(inUseIconManageConfigureVoMapOne, typeStatus, deviceTypes, iconManageConfigureVoDeviceTypeStatusVoMap,IconManageConfigureTypeEnum.lable(IconManageConfigureTypeEnum.TYPE1.code()),IconManageConfigureTypeEnum.TYPE1.code());
		} else if (2 == type2) {//路径图标
			/**
			 * 处理固定类型-路径图标
			 * 路径拓扑 图标样式展示  没有图标则不展示
			 */
			List<IconManageFixedType> fixedTypes = iconManageDao.findIconManageFixedType(1, null);//设备类型
			// 英文国际化配置
			if (LanguageEnum.ENGLISH.equals(LanguageUnits.getDefaultLocaleEnum())) {
				for (IconManageFixedType iconManageFixedType : fixedTypes) {
					if(StringUtils.isNotBlank(iconManageFixedType.getFnKey())) {
						iconManageFixedType.setName(languageConfigService.getMessage(iconManageFixedType.getFnKey(), LanguageUnits.getDefaultLocaleEnum()));
					}
				}
			}
			handleInUseIconManageFixedType(inUseIconManageConfigureVoMapOne, typeStatus, fixedTypes, iconManageConfigureVoFixedTypeTwoStatusVoMap,IconManageConfigureTypeEnum.lable(IconManageConfigureTypeEnum.TYPE2.code()),IconManageConfigureTypeEnum.TYPE2.code());
			//处理设备类型
			List<DeviceType> deviceTypes = iconManageDao.findDeviceType(null);//设备类型
			// 英文国际化配置
			if (LanguageEnum.ENGLISH.equals(LanguageUnits.getDefaultLocaleEnum())) {
				for (DeviceType deviceType : deviceTypes) {
					if(StringUtils.isNotBlank(deviceType.getFnKey())) {
						deviceType.setName(languageConfigService.getMessage(deviceType.getFnKey(), LanguageUnits.getDefaultLocaleEnum()));
					}
				}
			}
			handleInUseIconManageDeviceType(inUseIconManageConfigureVoMapOne, typeStatus, deviceTypes, iconManageConfigureVoDeviceTypeStatusVoMap,IconManageConfigureTypeEnum.lable(IconManageConfigureTypeEnum.TYPE1.code()),IconManageConfigureTypeEnum.TYPE1.code());
		}else{//物理拓扑
			/**
			 * 处理固定设备类型
			 * 物理拓扑 图标样式展示 没有图标则显示未知，先查询使用图标，比如：图标1，配置了设备类型：pc终端，pc终端有图标则使用该图标，没有则查询内置的pc终端是否存在图标，有则使用内置pc终端图标，没有则使用未知
			 */
			List<DeviceType> deviceTypes = iconManageDao.findDeviceType(null);//设备类型
			// 英文国际化配置
			if (LanguageEnum.ENGLISH.equals(LanguageUnits.getDefaultLocaleEnum())) {
				for (DeviceType deviceType : deviceTypes) {
					if(StringUtils.isNotBlank(deviceType.getFnKey())){
						deviceType.setName(languageConfigService.getMessage(deviceType.getFnKey() ,LanguageUnits.getDefaultLocaleEnum() ));
					}
				}
			}
			handleInUseIconManageDeviceType(inUseIconManageConfigureVoMapOne, typeStatus, deviceTypes, iconManageConfigureVoDeviceTypeStatusVoMap,IconManageConfigureTypeEnum.lable(IconManageConfigureTypeEnum.TYPE1.code()),IconManageConfigureTypeEnum.TYPE1.code());
		}
	}

	/**
	 * 分类处理设备类型map和固定类型map集合
	 * @param iconManageConfigureList
	 * @param iconManageConfigureVoDeviceTypeStatusVoMap
	 * @param iconManageConfigureVoFixedTypeOneStatusVoMap
	 */
	private void handleIconManageConfigureVoTypeStatusVoMap(List<IconManageConfigure> iconManageConfigureList, Map<Integer, List<IconManageConfigureVoDeviceTypeStatusVo>> iconManageConfigureVoDeviceTypeStatusVoMap, Map<Integer, List<IconManageConfigureVoDeviceTypeStatusVo>> iconManageConfigureVoFixedTypeOneStatusVoMap,Map<Integer, List<IconManageConfigureVoDeviceTypeStatusVo>> iconManageConfigureVoFixedTypeTwoStatusVoMap) {
		for (IconManageConfigure iconManageConfigure:iconManageConfigureList) {
			if(null != iconManageConfigure.getNodeType()){
				if(0 == iconManageConfigure.getNodeType()){
					if(null != iconManageConfigureVoDeviceTypeStatusVoMap.get(iconManageConfigure.getDeviceTypeId())){
						IconManageConfigureVoDeviceTypeStatusVo iconManageConfigureVoDeviceTypeStatusVo = new IconManageConfigureVoDeviceTypeStatusVo();
						iconManageConfigureVoDeviceTypeStatusVo.setIconManageConfigureId(iconManageConfigure.getId());
						iconManageConfigureVoDeviceTypeStatusVo.setImage(iconManageConfigure.getImage());
						iconManageConfigureVoDeviceTypeStatusVo.setName(iconManageConfigure.getName());
						iconManageConfigureVoDeviceTypeStatusVo.setType(iconManageConfigure.getType());
						iconManageConfigureVoDeviceTypeStatusVo.setTypeName(IconManageConfigureStatusEnum.lable(iconManageConfigure.getType()));
						iconManageConfigureVoDeviceTypeStatusVoMap.get(iconManageConfigure.getDeviceTypeId()).add(iconManageConfigureVoDeviceTypeStatusVo);
					}else{
						List<IconManageConfigureVoDeviceTypeStatusVo> iconManageConfigureVoDeviceTypeStatusVos = new ArrayList<>();
						IconManageConfigureVoDeviceTypeStatusVo iconManageConfigureVoDeviceTypeStatusVo = new IconManageConfigureVoDeviceTypeStatusVo();
						iconManageConfigureVoDeviceTypeStatusVo.setIconManageConfigureId(iconManageConfigure.getId());
						iconManageConfigureVoDeviceTypeStatusVo.setImage(iconManageConfigure.getImage());
						iconManageConfigureVoDeviceTypeStatusVo.setName(iconManageConfigure.getName());
						iconManageConfigureVoDeviceTypeStatusVo.setType(iconManageConfigure.getType());
						iconManageConfigureVoDeviceTypeStatusVo.setTypeName(IconManageConfigureStatusEnum.lable(iconManageConfigure.getType()));
						iconManageConfigureVoDeviceTypeStatusVos.add(iconManageConfigureVoDeviceTypeStatusVo);
						iconManageConfigureVoDeviceTypeStatusVoMap.put(iconManageConfigure.getDeviceTypeId(),iconManageConfigureVoDeviceTypeStatusVos);
					}
				}else if(1 == iconManageConfigure.getNodeType()){
					if(null != iconManageConfigureVoFixedTypeOneStatusVoMap.get(iconManageConfigure.getDeviceTypeId())){
						IconManageConfigureVoDeviceTypeStatusVo iconManageConfigureVoFixedTypeStatusVo = new IconManageConfigureVoDeviceTypeStatusVo();
						iconManageConfigureVoFixedTypeStatusVo.setIconManageConfigureId(iconManageConfigure.getId());
						iconManageConfigureVoFixedTypeStatusVo.setImage(iconManageConfigure.getImage());
						iconManageConfigureVoFixedTypeStatusVo.setName(iconManageConfigure.getName());
						iconManageConfigureVoFixedTypeStatusVo.setType(iconManageConfigure.getType());
						iconManageConfigureVoFixedTypeStatusVo.setTypeName(IconManageConfigureStatusEnum.lable(iconManageConfigure.getType()));
						iconManageConfigureVoFixedTypeOneStatusVoMap.get(iconManageConfigure.getDeviceTypeId()).add(iconManageConfigureVoFixedTypeStatusVo);
					}else{
						List<IconManageConfigureVoDeviceTypeStatusVo> iconManageConfigureVoFixedTypeStatusVos = new ArrayList<>();
						IconManageConfigureVoDeviceTypeStatusVo iconManageConfigureVoFixedTypeStatusVo = new IconManageConfigureVoDeviceTypeStatusVo();
						iconManageConfigureVoFixedTypeStatusVo.setIconManageConfigureId(iconManageConfigure.getId());
						iconManageConfigureVoFixedTypeStatusVo.setImage(iconManageConfigure.getImage());
						iconManageConfigureVoFixedTypeStatusVo.setName(iconManageConfigure.getName());
						iconManageConfigureVoFixedTypeStatusVo.setType(iconManageConfigure.getType());
						iconManageConfigureVoFixedTypeStatusVo.setTypeName(IconManageConfigureStatusEnum.lable(iconManageConfigure.getType()));
						iconManageConfigureVoFixedTypeStatusVos.add(iconManageConfigureVoFixedTypeStatusVo);
						iconManageConfigureVoFixedTypeOneStatusVoMap.put(iconManageConfigure.getDeviceTypeId(),iconManageConfigureVoFixedTypeStatusVos);
					}
				}else if(2 == iconManageConfigure.getNodeType()){
					if(null != iconManageConfigureVoFixedTypeTwoStatusVoMap.get(iconManageConfigure.getDeviceTypeId())){
						IconManageConfigureVoDeviceTypeStatusVo iconManageConfigureVoFixedTypeStatusVo = new IconManageConfigureVoDeviceTypeStatusVo();
						iconManageConfigureVoFixedTypeStatusVo.setIconManageConfigureId(iconManageConfigure.getId());
						iconManageConfigureVoFixedTypeStatusVo.setImage(iconManageConfigure.getImage());
						iconManageConfigureVoFixedTypeStatusVo.setName(iconManageConfigure.getName());
						iconManageConfigureVoFixedTypeStatusVo.setType(iconManageConfigure.getType());
						iconManageConfigureVoFixedTypeStatusVo.setTypeName(IconManageConfigureStatusEnum.lable(iconManageConfigure.getType()));
						iconManageConfigureVoFixedTypeTwoStatusVoMap.get(iconManageConfigure.getDeviceTypeId()).add(iconManageConfigureVoFixedTypeStatusVo);
					}else{
						List<IconManageConfigureVoDeviceTypeStatusVo> iconManageConfigureVoFixedTypeStatusVos = new ArrayList<>();
						IconManageConfigureVoDeviceTypeStatusVo iconManageConfigureVoFixedTypeStatusVo = new IconManageConfigureVoDeviceTypeStatusVo();
						iconManageConfigureVoFixedTypeStatusVo.setIconManageConfigureId(iconManageConfigure.getId());
						iconManageConfigureVoFixedTypeStatusVo.setImage(iconManageConfigure.getImage());
						iconManageConfigureVoFixedTypeStatusVo.setName(iconManageConfigure.getName());
						iconManageConfigureVoFixedTypeStatusVo.setType(iconManageConfigure.getType());
						iconManageConfigureVoFixedTypeStatusVo.setTypeName(IconManageConfigureStatusEnum.lable(iconManageConfigure.getType()));
						iconManageConfigureVoFixedTypeStatusVos.add(iconManageConfigureVoFixedTypeStatusVo);
						iconManageConfigureVoFixedTypeTwoStatusVoMap.put(iconManageConfigure.getDeviceTypeId(),iconManageConfigureVoFixedTypeStatusVos);
					}
				}
			}
		}
	}

	/**
	 * 处理固定类型
	 * @param iconManageConfigureVoTypeVos
	 * @param typeStatus
	 * @param fixedTypes
	 * @param iconManageConfigureVoFixedTypeStatusVoMap
	 */
	private void handleIconManageFixedType(List<IconManageConfigureVoDeviceTypeVo> iconManageConfigureVoTypeVos, List<Integer> typeStatus, List<IconManageFixedType> fixedTypes, Map<Integer, List<IconManageConfigureVoDeviceTypeStatusVo>> iconManageConfigureVoFixedTypeStatusVoMap,Integer nodeType) {
		for (IconManageFixedType iconManageFixedType:fixedTypes) {
			IconManageConfigureVoDeviceTypeVo iconManageConfigureVoFixedTypeVo = new IconManageConfigureVoDeviceTypeVo();
			iconManageConfigureVoFixedTypeVo.setDeviceTypeId(iconManageFixedType.getId());
			iconManageConfigureVoFixedTypeVo.setDeviceTypeName(iconManageFixedType.getName());
			if(null != iconManageConfigureVoFixedTypeStatusVoMap.get(iconManageFixedType.getId())){
				List<IconManageConfigureVoDeviceTypeStatusVo> iconManageConfigureVoFixedTypeStatusVos = iconManageConfigureVoFixedTypeStatusVoMap.get(iconManageFixedType.getId());
				List<Integer> existTypeStatus = iconManageConfigureVoFixedTypeStatusVos.stream().map(imc->imc.getType()).collect(Collectors.toList());
				for (Integer typeStatu:typeStatus) {
					if(!existTypeStatus.contains(typeStatu)){
						IconManageConfigureVoDeviceTypeStatusVo iconManageConfigureVoDeviceTypeStatusVo = new IconManageConfigureVoDeviceTypeStatusVo();
						iconManageConfigureVoDeviceTypeStatusVo.setIconManageConfigureId(null);
						iconManageConfigureVoDeviceTypeStatusVo.setImage(null);
						iconManageConfigureVoDeviceTypeStatusVo.setName(null);
						iconManageConfigureVoDeviceTypeStatusVo.setType(typeStatu);
						iconManageConfigureVoDeviceTypeStatusVo.setTypeName(IconManageConfigureStatusEnum.lable(typeStatu));
						iconManageConfigureVoFixedTypeStatusVos.add(iconManageConfigureVoDeviceTypeStatusVo);
					}
				}
				iconManageConfigureVoFixedTypeVo.setTypes(iconManageConfigureVoFixedTypeStatusVos);
				iconManageConfigureVoFixedTypeVo.setNodeType(nodeType);
			}else{
				List<IconManageConfigureVoDeviceTypeStatusVo> iconManageConfigureVoFixedTypeStatusVos = new ArrayList<>();
				for (Integer typeStatu:typeStatus) {
					IconManageConfigureVoDeviceTypeStatusVo iconManageConfigureVoDeviceTypeStatusVo = new IconManageConfigureVoDeviceTypeStatusVo();
					iconManageConfigureVoDeviceTypeStatusVo.setIconManageConfigureId(null);
					iconManageConfigureVoDeviceTypeStatusVo.setImage(null);
					iconManageConfigureVoDeviceTypeStatusVo.setName(null);
					iconManageConfigureVoDeviceTypeStatusVo.setType(typeStatu);
					iconManageConfigureVoDeviceTypeStatusVo.setTypeName(IconManageConfigureStatusEnum.lable(typeStatu));
					iconManageConfigureVoFixedTypeStatusVos.add(iconManageConfigureVoDeviceTypeStatusVo);
				}
				iconManageConfigureVoFixedTypeVo.setTypes(iconManageConfigureVoFixedTypeStatusVos);
				iconManageConfigureVoFixedTypeVo.setNodeType(nodeType);
			}
			iconManageConfigureVoTypeVos.add(iconManageConfigureVoFixedTypeVo);
		}
	}



	/**
	 * 处理固定类型
	 * @param typeStatus
	 * @param fixedTypes
	 * @param iconManageConfigureVoFixedTypeStatusVoMap
	 */
	private void handleInUseIconManageFixedType(Map<String,InUseIconManageConfigureVo> inUseIconManageConfigureVoMapOne, List<Integer> typeStatus, List<IconManageFixedType> fixedTypes, Map<Integer, List<IconManageConfigureVoDeviceTypeStatusVo>> iconManageConfigureVoFixedTypeStatusVoMap,String nodeTypeName,Integer nodeType) {
		for (IconManageFixedType iconManageFixedType:fixedTypes) {
			InUseIconManageConfigureVo iconManageConfigureVoFixedTypeVo = new InUseIconManageConfigureVo();
			iconManageConfigureVoFixedTypeVo.setDeviceTypeId(iconManageFixedType.getId());
			iconManageConfigureVoFixedTypeVo.setName(iconManageFixedType.getName());
			iconManageConfigureVoFixedTypeVo.setCode(iconManageFixedType.getCode());
			iconManageConfigureVoFixedTypeVo.setNodeType(nodeType);
			if(null != iconManageConfigureVoFixedTypeStatusVoMap.get(iconManageFixedType.getId())){
				List<IconManageConfigureVoDeviceTypeStatusVo> iconManageConfigureVoFixedTypeStatusVos = iconManageConfigureVoFixedTypeStatusVoMap.get(iconManageFixedType.getId());
				List<Integer> existTypeStatus = iconManageConfigureVoFixedTypeStatusVos.stream().map(imc->imc.getType()).collect(Collectors.toList());
				for (Integer typeStatu:typeStatus) {
					if(!existTypeStatus.contains(typeStatu)){
						IconManageConfigureVoDeviceTypeStatusVo iconManageConfigureVoDeviceTypeStatusVo = new IconManageConfigureVoDeviceTypeStatusVo();
						iconManageConfigureVoDeviceTypeStatusVo.setIconManageConfigureId(null);
						iconManageConfigureVoDeviceTypeStatusVo.setImage(null);
						iconManageConfigureVoDeviceTypeStatusVo.setName(null);
						iconManageConfigureVoDeviceTypeStatusVo.setType(typeStatu);
						iconManageConfigureVoDeviceTypeStatusVo.setTypeName(IconManageConfigureStatusEnum.lable(typeStatu));
						iconManageConfigureVoFixedTypeStatusVos.add(iconManageConfigureVoDeviceTypeStatusVo);
					}
				}
				iconManageConfigureVoFixedTypeVo.setTypes(iconManageConfigureVoFixedTypeStatusVos);
			}else{
				List<IconManageConfigureVoDeviceTypeStatusVo> iconManageConfigureVoFixedTypeStatusVos = new ArrayList<>();
				for (Integer typeStatu:typeStatus) {
					IconManageConfigureVoDeviceTypeStatusVo iconManageConfigureVoDeviceTypeStatusVo = new IconManageConfigureVoDeviceTypeStatusVo();
					iconManageConfigureVoDeviceTypeStatusVo.setIconManageConfigureId(null);
					iconManageConfigureVoDeviceTypeStatusVo.setImage(null);
					iconManageConfigureVoDeviceTypeStatusVo.setName(null);
					iconManageConfigureVoDeviceTypeStatusVo.setType(typeStatu);
					iconManageConfigureVoDeviceTypeStatusVo.setTypeName(IconManageConfigureStatusEnum.lable(typeStatu));
					iconManageConfigureVoFixedTypeStatusVos.add(iconManageConfigureVoDeviceTypeStatusVo);
				}
				iconManageConfigureVoFixedTypeVo.setTypes(iconManageConfigureVoFixedTypeStatusVos);
			}
			inUseIconManageConfigureVoMapOne.put(iconManageConfigureVoFixedTypeVo.getDeviceTypeId()+nodeTypeName,iconManageConfigureVoFixedTypeVo);
		}
	}

	/**
	 * 处理设备类型
	 * @param iconManageConfigureVoTypeVos
	 * @param typeStatus
	 * @param deviceTypes
	 * @param iconManageConfigureVoDeviceTypeStatusVoMap
	 */
	private void handleIconManageDeviceType(List<IconManageConfigureVoDeviceTypeVo> iconManageConfigureVoTypeVos, List<Integer> typeStatus, List<DeviceType> deviceTypes, Map<Integer, List<IconManageConfigureVoDeviceTypeStatusVo>> iconManageConfigureVoDeviceTypeStatusVoMap) {
		for (DeviceType deviceType:deviceTypes) {
			IconManageConfigureVoDeviceTypeVo iconManageConfigureVoDeviceTypeVo = new IconManageConfigureVoDeviceTypeVo();
			iconManageConfigureVoDeviceTypeVo.setDeviceTypeId(deviceType.getId());
			iconManageConfigureVoDeviceTypeVo.setDeviceTypeName(deviceType.getName());
			if(null != iconManageConfigureVoDeviceTypeStatusVoMap.get(deviceType.getId())){
				List<IconManageConfigureVoDeviceTypeStatusVo> iconManageConfigureVoDeviceTypeStatusVos = iconManageConfigureVoDeviceTypeStatusVoMap.get(deviceType.getId());
				List<Integer> existTypeStatus = iconManageConfigureVoDeviceTypeStatusVos.stream().map(imc->imc.getType()).collect(Collectors.toList());
				for (Integer typeStatu:typeStatus) {
					if(!existTypeStatus.contains(typeStatu)){
						IconManageConfigureVoDeviceTypeStatusVo iconManageConfigureVoDeviceTypeStatusVo = new IconManageConfigureVoDeviceTypeStatusVo();
						iconManageConfigureVoDeviceTypeStatusVo.setIconManageConfigureId(null);
						iconManageConfigureVoDeviceTypeStatusVo.setImage(null);
						iconManageConfigureVoDeviceTypeStatusVo.setName(null);
						iconManageConfigureVoDeviceTypeStatusVo.setType(typeStatu);
						iconManageConfigureVoDeviceTypeStatusVo.setTypeName(IconManageConfigureStatusEnum.lable(typeStatu));
						iconManageConfigureVoDeviceTypeStatusVos.add(iconManageConfigureVoDeviceTypeStatusVo);
					}
				}
				iconManageConfigureVoDeviceTypeVo.setTypes(iconManageConfigureVoDeviceTypeStatusVos);
				iconManageConfigureVoDeviceTypeVo.setNodeType(0);
			}else{
				List<IconManageConfigureVoDeviceTypeStatusVo> iconManageConfigureVoDeviceTypeStatusVos = new ArrayList<>();
				for (Integer typeStatu:typeStatus) {
					IconManageConfigureVoDeviceTypeStatusVo iconManageConfigureVoDeviceTypeStatusVo = new IconManageConfigureVoDeviceTypeStatusVo();
					iconManageConfigureVoDeviceTypeStatusVo.setIconManageConfigureId(null);
					iconManageConfigureVoDeviceTypeStatusVo.setImage(null);
					iconManageConfigureVoDeviceTypeStatusVo.setName(null);
					iconManageConfigureVoDeviceTypeStatusVo.setType(typeStatu);
					iconManageConfigureVoDeviceTypeStatusVo.setTypeName(IconManageConfigureStatusEnum.lable(typeStatu));
					iconManageConfigureVoDeviceTypeStatusVos.add(iconManageConfigureVoDeviceTypeStatusVo);
				}
				iconManageConfigureVoDeviceTypeVo.setTypes(iconManageConfigureVoDeviceTypeStatusVos);
				iconManageConfigureVoDeviceTypeVo.setNodeType(0);
			}
			iconManageConfigureVoTypeVos.add(iconManageConfigureVoDeviceTypeVo);
		}
	}

	/**
	 * 处理设备类型
	 * @param iconManageConfigureVoTypeVos
	 * @param typeStatus
	 * @param deviceTypes
	 * @param iconManageConfigureVoDeviceTypeStatusVoMap
	 */
	private void handleInUseIconManageDeviceType(Map<String,InUseIconManageConfigureVo> inUseIconManageConfigureVoMap, List<Integer> typeStatus, List<DeviceType> deviceTypes, Map<Integer, List<IconManageConfigureVoDeviceTypeStatusVo>> iconManageConfigureVoDeviceTypeStatusVoMap,String nodeTypeName,Integer nodeType) {
		for (DeviceType deviceType:deviceTypes) {
			InUseIconManageConfigureVo iconManageConfigureVoDeviceTypeVo = new InUseIconManageConfigureVo();
			iconManageConfigureVoDeviceTypeVo.setDeviceTypeId(deviceType.getId());
			iconManageConfigureVoDeviceTypeVo.setName(deviceType.getName());
			iconManageConfigureVoDeviceTypeVo.setCode(deviceType.getShowCode());
			iconManageConfigureVoDeviceTypeVo.setNodeType(nodeType);
			if(null != iconManageConfigureVoDeviceTypeStatusVoMap.get(deviceType.getId())){
				List<IconManageConfigureVoDeviceTypeStatusVo> iconManageConfigureVoDeviceTypeStatusVos = iconManageConfigureVoDeviceTypeStatusVoMap.get(deviceType.getId());
				List<Integer> existTypeStatus = iconManageConfigureVoDeviceTypeStatusVos.stream().map(imc->imc.getType()).collect(Collectors.toList());
				for (Integer typeStatu:typeStatus) {
					if(!existTypeStatus.contains(typeStatu)){
						IconManageConfigureVoDeviceTypeStatusVo iconManageConfigureVoDeviceTypeStatusVo = new IconManageConfigureVoDeviceTypeStatusVo();
						iconManageConfigureVoDeviceTypeStatusVo.setIconManageConfigureId(null);
						iconManageConfigureVoDeviceTypeStatusVo.setImage(null);
						iconManageConfigureVoDeviceTypeStatusVo.setName(null);
						iconManageConfigureVoDeviceTypeStatusVo.setType(typeStatu);
						iconManageConfigureVoDeviceTypeStatusVo.setTypeName(IconManageConfigureStatusEnum.lable(typeStatu));
						iconManageConfigureVoDeviceTypeStatusVos.add(iconManageConfigureVoDeviceTypeStatusVo);
					}
				}
				iconManageConfigureVoDeviceTypeVo.setTypes(iconManageConfigureVoDeviceTypeStatusVos);
			}else{
				List<IconManageConfigureVoDeviceTypeStatusVo> iconManageConfigureVoDeviceTypeStatusVos = new ArrayList<>();
				for (Integer typeStatu:typeStatus) {
					IconManageConfigureVoDeviceTypeStatusVo iconManageConfigureVoDeviceTypeStatusVo = new IconManageConfigureVoDeviceTypeStatusVo();
					iconManageConfigureVoDeviceTypeStatusVo.setIconManageConfigureId(null);
					iconManageConfigureVoDeviceTypeStatusVo.setImage(null);
					iconManageConfigureVoDeviceTypeStatusVo.setName(null);
					iconManageConfigureVoDeviceTypeStatusVo.setType(typeStatu);
					iconManageConfigureVoDeviceTypeStatusVo.setTypeName(IconManageConfigureStatusEnum.lable(typeStatu));
					iconManageConfigureVoDeviceTypeStatusVos.add(iconManageConfigureVoDeviceTypeStatusVo);
				}
				iconManageConfigureVoDeviceTypeVo.setTypes(iconManageConfigureVoDeviceTypeStatusVos);
			}
			inUseIconManageConfigureVoMap.put(iconManageConfigureVoDeviceTypeVo.getDeviceTypeId()+nodeTypeName,iconManageConfigureVoDeviceTypeVo);
		}
	}

	@Override
	public Result<?> checkParamIconManageConfigure(IconManageConfigure iconManageConfigure) {
		if(null == iconManageConfigure.getIconManageId()){
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("iconmanage.iconManageIdIsEmpty"));
		}
		if(null == iconManageConfigure.getDeviceTypeId()){
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("iconmanage.deviceTypeIdIsEmpty"));
		}
		if(null == iconManageConfigure.getType()){
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("iconmanage.deviceTypeStatusIsEmpty"));
		}
		List<Integer> typeStatus = new ArrayList<>(Arrays.asList(typeStatusArr));
		if(!typeStatus.contains(iconManageConfigure.getType())){
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("iconmanage.deviceTypeStatusIsError"));
		}
		if(null == iconManageConfigure.getNodeType()){
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("iconmanage.nodeTypeIsEmpty"));
		}
		return new Result<>(MessageEnum.SUCCESS);
	}

	@Override
	public Result<?> updateIconManageConfigure(IconManageConfigure iconManageConfigure, HttpServletRequest request) throws ServiceException {
		IconManageConfigure iconManageConfigureVo = iconManageDao.getIconManageConfigureByIconManageIdAndDeviceIdAndStatus(iconManageConfigure);
		iconManageConfigure.setModifyTime(new Date());
		//处理图片格式
		if (handleIconManageConfigureImage(iconManageConfigure, request))
		return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("lisence.FileSizeExceeds"));

		if(null == iconManageConfigureVo){
			iconManageConfigure.setCreateTime(new Date());
			iconManageDao.insertIconManageConfigure(iconManageConfigure);
		}else{
			// 更新数据
			iconManageConfigure.setId(iconManageConfigureVo.getId());
			iconManageDao.updateIconManageConfigure(iconManageConfigure);
		}
		LogContent data = new LogContent();
		data.setId(iconManageConfigure.getId() != null ? String.valueOf(iconManageConfigure.getId()) : "");
		return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
	}

	/**
	 * 处理图标管理图片
	 * @param iconManageConfigure
	 * @param request
	 * @return
	 * @throws ServiceException
	 */
	private boolean handleIconManageConfigureImage(IconManageConfigure iconManageConfigure, HttpServletRequest request) throws ServiceException {
		MultipartFile file = null;
		boolean isMultipart = ServletUtils.isMultipartRequest(request);

		if (isMultipart) {
			MultipartHttpServletRequest multipartRequest = ServletUtils.getMultipartRequest(request);
			file = multipartRequest.getFile("file");
		}
		if (file != null) {
			fileFormatCheck("png,PNG", file);
			if (file.getSize() > BaseConstant.FIGURE_1 * BaseConstant.FIGURE_1024 * BaseConstant.FIGURE_1024) {
				return true;
			}
			byte[] bytes = null;
			try {
				bytes = file.getBytes();
			} catch (Exception e) {
				throw new RuntimeException(localeMessage.getMessage("lisence.TRFIIE"));
			}
			iconManageConfigure.setImage(bytes);
		}
		return false;
	}

	/**
	 * 检查图片格式
	 * @param fileFormats
	 * @param file
	 * @throws ServiceException
	 */
	public void fileFormatCheck(String fileFormats, MultipartFile file) throws ServiceException {
		if (!Objects.isNull(file) && !file.isEmpty()) {
			List<String> formats = Arrays.asList(fileFormats.split(","));
			String fileName = file.getOriginalFilename();
			if (fileName.indexOf(".") != -1) {
				String fileFormat = fileName.substring(fileName.lastIndexOf(".") + 1, fileName.length());
				if (!formats.contains(fileFormat)) {
					throw new ServiceException(this.localeMessage.getMessage("core.file1") + " " + fileFormats + " " + this.localeMessage.getMessage("core.file2"));
				}
			} else {
				throw new ServiceException(this.localeMessage.getMessage("core.file1") + " " + fileFormats + " " + this.localeMessage.getMessage("core.file2"));
			}
		} else {
			throw new ServiceException(this.localeMessage.getMessage("core.fileIsNull"));
		}
	}


	@Override
	public Result<?> setIconManageUseStatus(Integer id) {
		IconManageVo iconManageVo = iconManageDao.getIconManageVoDetailById(id);
		if(null == iconManageVo){
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("iconmanage.dataIsNotExist"));
		}
		iconManageDao.updateIconManageUseStatusByType(iconManageVo.getType(),1);
		iconManageDao.updateIconManageUseStatusById(iconManageVo.getId(),1);
		LogContent data = new LogContent();
		data.setId(iconManageVo.getId() != null ? String.valueOf(iconManageVo.getId()) : "");
		return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
	}

	@Override
	public Result<?> checkParam(IconManage iconManage) {
		if(StringUtils.isBlank(iconManage.getName())){
			return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("iconmanage.nameIsEmpty"));
		}
		if (StringUtils.isNotBlank(iconManage.getName())) {
			ResultCk result = CheckUtil.checkStringLength(iconManage.getName(), 50);
			if (!result.isSuccess()) {
				return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("iconmanage.name").concat(result.getMsg()));
			}
		}
		if (StringUtils.isNotBlank(iconManage.getMarks())) {
			ResultCk result = CheckUtil.checkStringLength(iconManage.getMarks(), 200);
			if (!result.isSuccess()) {
				return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("iconmanage.describe").concat(result.getMsg()));
			}
		}

		return new Result<>(MessageEnum.SUCCESS);
	}


}
