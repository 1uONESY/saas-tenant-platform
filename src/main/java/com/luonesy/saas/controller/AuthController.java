package com.luonesy.saas.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.luonesy.saas.dto.LoginRequest;
import com.luonesy.saas.dto.LoginResponse;
import com.luonesy.saas.entity.SysTenant;
import com.luonesy.saas.entity.SysUser;
import com.luonesy.saas.mapper.SysTenantMapper;
import com.luonesy.saas.mapper.SysUserMapper;
import com.luonesy.saas.security.LoginUser;
import com.luonesy.saas.security.LoginUserHolder;
import com.luonesy.saas.service.PermissionService;
import com.luonesy.saas.tenant.TenantContext;
import com.luonesy.saas.util.JwtUtil;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final SysTenantMapper tenantMapper;
    private final SysUserMapper userMapper;
    private final JwtUtil jwtUtil;
    private final PermissionService permissionService;

    public AuthController(SysTenantMapper tenantMapper, SysUserMapper userMapper, JwtUtil jwtUtil,
                          PermissionService permissionService) {
        this.tenantMapper = tenantMapper;
        this.userMapper = userMapper;
        this.jwtUtil = jwtUtil;
        this.permissionService = permissionService;
    }

    /** 前端一次性拿到：我是谁、什么角色、能点哪些按钮、能看到哪些菜单 */
    @GetMapping("/me")
    public Map<String, Object> me() {
        LoginUser current = LoginUserHolder.get();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("userId", current.getUserId());
        result.put("username", current.getUsername());
        result.put("tenantId", current.getTenantId());
        result.put("deptId", current.getDeptId());
        result.put("dataScope", current.getDataScope());
        result.put("roles", permissionService.roleNames(current.getUserId()));
        result.put("perms", current.getPerms());
        result.put("menus", permissionService.menuTree(current.getUserId()));
        return result;
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest req) {
        if (req.tenantCode() == null || req.username() == null || req.password() == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "tenantCode / username / password 不能为空"));
        }

        // 1. 按租户编码找租户。sys_tenant 在插件里已 ignoreTable，这里查是正常全表查
        SysTenant tenant = tenantMapper.selectOne(
                new LambdaQueryWrapper<SysTenant>().eq(SysTenant::getCode, req.tenantCode()));
        if (tenant == null || tenant.getStatus() == null || tenant.getStatus() != 1) {
            return ResponseEntity.status(401).body(Map.of("message", "租户不存在或已停用"));
        }

        try {
            // 2. 先写上下文，后面查 sys_user 自动带上 WHERE tenant_id = ?
            TenantContext.setTenantId(tenant.getId());

            SysUser user = userMapper.selectOne(
                    new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, req.username()));
            // 教学项目明文比对，生产必须用 BCrypt
            if (user == null || !user.getPassword().equals(req.password())) {
                return ResponseEntity.status(401).body(Map.of("message", "用户名或密码错误"));
            }

            // 3. 签发 token，把 tenantId 塞进 payload
            String token = jwtUtil.generate(user.getId(), tenant.getId(), user.getUsername());
            return ResponseEntity.ok(new LoginResponse(token, user.getId(), tenant.getId(), user.getUsername()));
        } finally {
            TenantContext.clear();
        }
    }
}
