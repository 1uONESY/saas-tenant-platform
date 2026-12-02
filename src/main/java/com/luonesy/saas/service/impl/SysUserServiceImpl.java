package com.luonesy.saas.service.impl;

import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.luonesy.saas.entity.SysUser;
import com.luonesy.saas.mapper.SysUserMapper;
import com.luonesy.saas.service.SysUserService;
import org.springframework.stereotype.Service;

@Service
public class SysUserServiceImpl extends ServiceImpl<SysUserMapper, SysUser> implements SysUserService {
}

