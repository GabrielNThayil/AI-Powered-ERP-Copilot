package com.example.erp.support;

import com.example.erp.entity.User;
import com.example.erp.security.service.UserPrinciple;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.test.context.support.WithSecurityContextFactory;

import java.util.UUID;

public class WithMockUserPrincipleSecurityContextFactory implements WithSecurityContextFactory<WithMockUserPrinciple> {

    @Override
    public SecurityContext createSecurityContext(WithMockUserPrinciple annotation) {
        User user = User.builder()
                .id(UUID.randomUUID())
                .name("Test " + annotation.role())
                .email(annotation.email())
                .password("unused")
                .role(User.Role.valueOf(annotation.role()))
                .status(User.Status.ACTIVE)
                .build();
        UserPrinciple principal = new UserPrinciple(user);
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
        return context;
    }
}
