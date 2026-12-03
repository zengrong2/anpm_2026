package com.wdkj.plugs.pathtopo.web;

import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IUserQueryService;
import com.wdkj.plugs.model.vo.VNodeTopologyResult;
import com.wdkj.plugs.pathtopo.service.IPathTopoService;
import com.wdkj.plugs.utils.cache.CacheUtil;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.enu.MessageEnum;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.annotation.Resource;
import java.util.List;


/**
 * @ClassName PathTopoController
 * @Description TODO
 * @Author Mr.xie
 * @Date 2021/5/18 15:10
 */
@RestController
@RequestMapping("/pathTopoLargeScreen")
public class PathTopoLargeScreenController {

    private static Logger logger = LoggerFactory.getLogger(PathTopoLargeScreenController.class);

    @Autowired
    private IPathTopoService pathTopoService;
    @Resource
    private IUserQueryService userQueryService;

    @Value("${cacheExpirationTime:300000}")
    private Integer cacheExpirationTime;

    /**
     * 获取路径拓扑图
     *
     * @Return com.wdkj.plugs.core.model.to.Result<?>
     * @date 2021/5/18
     */
    @PostMapping("/getPathTopologyLargeScreenResult")
    public Result<?> getPathTopologyResult(Integer topologyId, Boolean flag,Integer pathtopoType) {
        try {
            User user = userQueryService.findByUserId(BaseConstant.FIGURE_1);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO.lable());
            }
            List<Integer> orgIds = null;
            Integer creatorId = null;
            Integer roleRange = user.getRoleRange();
            if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                    orgIds = user.getOrg().getChildrenIds();
                } else if (Role.AUTH_PERM_SELF == roleRange) {
                    creatorId = user.getId();
                }
            }

//            VNodeTopologyResult pathTopologyResult = pathTopoService.getPathTopologyResult(orgIds, creatorId, topologyId, flag, user,null,null);
//            pathTopoService.pathTopologyResultHandleAliases(pathTopologyResult);
//            return new Result<>(MessageEnum.SUCCESS, pathTopologyResult);

            String apiUrl = "getPathTopologyLargeScreenResult";
            String cacheKey = apiUrl + "_" + topologyId;
            VNodeTopologyResult pathTopologyResultReal = (VNodeTopologyResult) CacheUtil.get(cacheKey);
            if (null == pathTopologyResultReal) {
                VNodeTopologyResult pathTopologyResult = pathTopoService.getPathTopologyResult(orgIds, creatorId, topologyId, flag, user, null, null,2,pathtopoType);
                pathTopoService.pathTopologyResultHandleAliases(pathTopologyResult);
                CacheUtil.put(cacheKey, pathTopologyResult, cacheExpirationTime);
                pathTopologyResultReal = pathTopologyResult;
            }
            return new Result<>(MessageEnum.SUCCESS, pathTopologyResultReal);


        } catch (Exception e) {
            logger.error("PathTopoLargeScreenController-getPathTopologyResult Error=>", e);
        }
        return new Result<>(MessageEnum.FAIL);
    }


    /**
     * 获取路径拓扑纤维图
     *
     * @Return com.wdkj.plugs.core.model.to.Result<?>
     * @date 2023/3/27
     */
    @PostMapping("/getPathFibreTopoLargeScreenResult")
    public Result<?> getPathFibreTopoResult(Integer topologyId,Integer pathtopoType) {
        try {
            User user = userQueryService.findByUserId(BaseConstant.FIGURE_1);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            List<Integer> orgIds = null;
            Integer creatorId = null;
            Integer roleRange = user.getRoleRange();
            if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                    orgIds = user.getOrg().getChildrenIds();
                } else if (Role.AUTH_PERM_SELF == roleRange) {
                    creatorId = user.getId();
                }
            }
            // 组装节点集合和对端节点集合
//            return pathTopoService.getPathFibreTopoResult(orgIds, creatorId, topologyId);

            String apiUrl = "getPathFibreTopoLargeScreenResult";
            String cacheKey = apiUrl + "_" + topologyId;
            Result<?> pathFibreTopoResultReal = (Result<?>) CacheUtil.get(cacheKey);
            if (null == pathFibreTopoResultReal) {
                Result<?> pathFibreTopoResult = pathTopoService.getPathFibreTopoResult(orgIds, creatorId, topologyId,pathtopoType);
                CacheUtil.put(cacheKey, pathFibreTopoResult, cacheExpirationTime);
                pathFibreTopoResultReal = pathFibreTopoResult;
            }
            return pathFibreTopoResultReal;
        } catch (Exception e) {
            logger.error("PathTopoLargeScreenController-getPathFibreTopoResult Error=>", e);
        }
        return new Result<>(MessageEnum.FAIL);
    }
}
