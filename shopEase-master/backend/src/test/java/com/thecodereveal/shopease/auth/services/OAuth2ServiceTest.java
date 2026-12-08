package com.thecodereveal.shopease.auth.services;

import com.thecodereveal.shopease.auth.entities.Authority;
import com.thecodereveal.shopease.auth.entities.AuthProvider;
import com.thecodereveal.shopease.auth.entities.User;
import com.thecodereveal.shopease.auth.repositories.UserDetailRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.core.user.OAuth2User;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OAuth2ServiceTest {

    @Mock
    private UserDetailRepository userDetailRepository;

    @Mock
    private AuthorityService authorityService;

    @Mock
    private OAuth2AccountLinkService accountLinkService;

    @InjectMocks
    private OAuth2Service oAuth2Service;

    @Test
    void acceptsAnExistingLinkedManualAccount() {
        OAuth2User googlePrincipal = verifiedGooglePrincipal("Customer@Example.test");
        User linkedUser = User.builder()
                .email("customer@example.test")
                .provider(AuthProvider.MANUAL_AND_GOOGLE)
                .build();
        when(accountLinkService.resolveOrLinkVerifiedGoogleAccount(googlePrincipal))
                .thenReturn(linkedUser);

        assertSame(linkedUser, oAuth2Service.getOrCreateGoogleUser(googlePrincipal));
        verify(userDetailRepository, never()).save(any(User.class));
        verify(authorityService, never()).getUserAuthority();
    }

    @Test
    void existingGoogleAccountKeepsItsExistingAuthorities() {
        OAuth2User googlePrincipal = verifiedGooglePrincipal("customer@example.test");
        User existingGoogleUser = User.builder()
                .email("customer@example.test")
                .provider("google")
                .build();
        when(accountLinkService.resolveOrLinkVerifiedGoogleAccount(googlePrincipal))
                .thenReturn(existingGoogleUser);

        User resolved = oAuth2Service.getOrCreateGoogleUser(googlePrincipal);

        assertSame(existingGoogleUser, resolved);
        verify(userDetailRepository, never()).save(any(User.class));
        verify(authorityService, never()).getUserAuthority();
    }

    @Test
    void newGoogleAccountGetsTheExistingUserAuthority() {
        OAuth2User googlePrincipal = verifiedGooglePrincipal("Customer@Example.test");
        when(accountLinkService.resolveOrLinkVerifiedGoogleAccount(googlePrincipal))
                .thenReturn(null);
        when(googlePrincipal.getAttribute("given_name")).thenReturn("Casey");
        when(googlePrincipal.getAttribute("family_name")).thenReturn("Shopper");
        Authority userAuthority = Authority.builder().roleCode("USER").build();
        when(userDetailRepository.findByEmailIgnoreCase("customer@example.test"))
                .thenReturn(null);
        when(authorityService.getUserAuthority()).thenReturn(List.of(userAuthority));
        when(userDetailRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        User created = oAuth2Service.getOrCreateGoogleUser(googlePrincipal);

        assertEquals("customer@example.test", created.getEmail());
        assertEquals("google", created.getProvider());
        assertEquals(List.of(userAuthority), created.getAuthorities());
        verify(userDetailRepository).save(any(User.class));
    }

    private OAuth2User verifiedGooglePrincipal(String email) {
        OAuth2User principal = org.mockito.Mockito.mock(OAuth2User.class);
        when(principal.getAttribute("email")).thenReturn(email);
        when(principal.getAttribute("email_verified")).thenReturn(true);
        return principal;
    }
}
