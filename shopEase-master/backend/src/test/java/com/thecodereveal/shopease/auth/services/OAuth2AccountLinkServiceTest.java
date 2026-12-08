package com.thecodereveal.shopease.auth.services;

import com.thecodereveal.shopease.auth.entities.AuthProvider;
import com.thecodereveal.shopease.auth.entities.Authority;
import com.thecodereveal.shopease.auth.entities.User;
import com.thecodereveal.shopease.entities.Address;
import com.thecodereveal.shopease.auth.repositories.UserDetailRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.user.OAuth2User;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OAuth2AccountLinkServiceTest {

    @Mock
    private UserDetailRepository userDetailRepository;

    @InjectMocks
    private OAuth2AccountLinkService accountLinkService;

    @Test
    void linksVerifiedGoogleEmailToExistingManualAccountAndPreservesAccountData() {
        UUID userId = UUID.randomUUID();
        String passwordHash = "$2a$10$original-encoded-password";
        Date createdOn = new Date(1_700_000_000_000L);
        Date updatedOn = new Date(1_710_000_000_000L);
        Authority userRole = Authority.builder().roleCode("USER").build();
        List<Authority> roles = new ArrayList<>(List.of(userRole));
        List<Address> addresses = new ArrayList<>(List.of(mock(Address.class)));
        User manualUser = User.builder()
                .id(userId)
                .firstName("Maya")
                .lastName("Rao")
                .email("Maya.Rao@example.test")
                .phoneNumber("9876543210")
                .password(passwordHash)
                .provider(AuthProvider.MANUAL)
                .enabled(true)
                .tokenVersion(4L)
                .createdOn(createdOn)
                .updatedOn(updatedOn)
                .authorities(roles)
                .addressList(addresses)
                .build();

        OAuth2User googleUser = verifiedGoogleUser("maya.rao@example.test", true);
        when(userDetailRepository.findByEmailIgnoreCaseForUpdate("maya.rao@example.test"))
                .thenReturn(Optional.of(manualUser));
        when(userDetailRepository.save(manualUser)).thenReturn(manualUser);

        User linked = accountLinkService.resolveOrLinkVerifiedGoogleAccount(googleUser);

        assertSame(manualUser, linked);
        assertEquals(userId, linked.getId());
        assertEquals("Maya.Rao@example.test", linked.getEmail());
        assertEquals("Maya", linked.getFirstName());
        assertEquals("Rao", linked.getLastName());
        assertEquals("9876543210", linked.getPhoneNumber());
        assertEquals(passwordHash, linked.getPassword());
        assertEquals(AuthProvider.MANUAL_AND_GOOGLE, linked.getProvider());
        assertTrue(AuthProvider.supportsManualLogin(linked.getProvider()));
        assertTrue(AuthProvider.supportsGoogleLogin(linked.getProvider()));
        assertEquals(4L, linked.getTokenVersion());
        assertSame(createdOn, linked.getCreatedOn());
        assertSame(updatedOn, linked.getUpdatedOn());
        assertSame(roles, linked.getAuthorities());
        assertSame(addresses, linked.getAddressList());
        verify(userDetailRepository).save(manualUser);
    }

    @Test
    void acceptsExistingGoogleAccountWithoutSavingItAgain() {
        User googleAccount = User.builder()
                .email("customer@example.test")
                .provider(AuthProvider.GOOGLE)
                .enabled(true)
                .build();
        when(userDetailRepository.findByEmailIgnoreCaseForUpdate("customer@example.test"))
                .thenReturn(Optional.of(googleAccount));

        assertSame(googleAccount, accountLinkService.resolveOrLinkVerifiedGoogleAccount(
                verifiedGoogleUser("customer@example.test", true)
        ));
        verify(userDetailRepository, never()).save(googleAccount);
    }

    @Test
    void returnsNullWhenNoAccountExistsSoGoogleRegistrationCanCreateOne() {
        when(userDetailRepository.findByEmailIgnoreCaseForUpdate("new@example.test"))
                .thenReturn(Optional.empty());

        assertNull(accountLinkService.resolveOrLinkVerifiedGoogleAccount(
                verifiedGoogleUser("new@example.test", true)
        ));
        verify(userDetailRepository, never()).save(org.mockito.ArgumentMatchers.any(User.class));
    }

    @Test
    void rejectsDisabledManualAccountWithoutLinkingIt() {
        User disabledManualAccount = User.builder()
                .email("customer@example.test")
                .provider(AuthProvider.MANUAL)
                .password("encoded-password")
                .enabled(false)
                .build();
        when(userDetailRepository.findByEmailIgnoreCaseForUpdate("customer@example.test"))
                .thenReturn(Optional.of(disabledManualAccount));

        OAuth2AuthenticationException exception = assertThrows(
                OAuth2AuthenticationException.class,
                () -> accountLinkService.resolveOrLinkVerifiedGoogleAccount(
                        verifiedGoogleUser("customer@example.test", true)
                )
        );

        assertEquals("account_inactive", exception.getError().getErrorCode());
        verify(userDetailRepository, never()).save(disabledManualAccount);
    }

    @Test
    void rejectsUnverifiedGoogleEmailBeforeLookingUpAnAccount() {
        OAuth2AuthenticationException exception = assertThrows(
                OAuth2AuthenticationException.class,
                () -> accountLinkService.resolveOrLinkVerifiedGoogleAccount(
                        verifiedGoogleUser("customer@example.test", false)
                )
        );

        assertEquals("email_unverified", exception.getError().getErrorCode());
        verifyNoInteractions(userDetailRepository);
    }

    @Test
    void refusesAccountsWithoutAnExistingPasswordCredential() {
        User manualAccountWithoutPassword = User.builder()
                .email("customer@example.test")
                .provider(AuthProvider.MANUAL)
                .enabled(true)
                .build();
        when(userDetailRepository.findByEmailIgnoreCaseForUpdate("customer@example.test"))
                .thenReturn(Optional.of(manualAccountWithoutPassword));

        OAuth2AuthenticationException exception = assertThrows(
                OAuth2AuthenticationException.class,
                () -> accountLinkService.resolveOrLinkVerifiedGoogleAccount(
                        verifiedGoogleUser("customer@example.test", true)
                )
        );

        assertEquals("account_provider_mismatch", exception.getError().getErrorCode());
        verify(userDetailRepository, never()).save(manualAccountWithoutPassword);
    }

    @Test
    void refusesToLinkAccountsOwnedByAnotherProvider() {
        User otherProviderAccount = User.builder()
                .email("customer@example.test")
                .provider("enterprise")
                .enabled(true)
                .build();
        when(userDetailRepository.findByEmailIgnoreCaseForUpdate("customer@example.test"))
                .thenReturn(Optional.of(otherProviderAccount));

        OAuth2AuthenticationException exception = assertThrows(
                OAuth2AuthenticationException.class,
                () -> accountLinkService.resolveOrLinkVerifiedGoogleAccount(
                        verifiedGoogleUser("customer@example.test", true)
                )
        );

        assertEquals("account_provider_mismatch", exception.getError().getErrorCode());
        verify(userDetailRepository, never()).save(otherProviderAccount);
    }

    private OAuth2User verifiedGoogleUser(String email, boolean verified) {
        OAuth2User googleUser = mock(OAuth2User.class);
        when(googleUser.getAttribute("email")).thenReturn(email);
        when(googleUser.getAttribute("email_verified")).thenReturn(verified);
        return googleUser;
    }
}
