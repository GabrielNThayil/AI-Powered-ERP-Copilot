package com.example.erp.support;

import org.springframework.security.test.context.support.WithSecurityContext;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Runs a test as a logged-in user, authenticated the same way the JWT filter does it:
 * with a {@link com.example.erp.security.service.UserPrinciple} that wraps a {@link com.example.erp.entity.User}.
 * (Spring's @WithMockUser uses a generic principal, which controllers can't resolve to a User entity.)
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.METHOD, ElementType.TYPE})
@WithSecurityContext(factory = WithMockUserPrincipleSecurityContextFactory.class)
public @interface WithMockUserPrinciple {

    String role() default "ADMIN";

    String email() default "admin@example.com";
}
