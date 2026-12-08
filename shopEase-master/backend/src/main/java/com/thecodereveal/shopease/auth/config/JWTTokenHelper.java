package com.thecodereveal.shopease.auth.config;

import com.thecodereveal.shopease.auth.entities.User;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.util.Date;

@Component
public class JWTTokenHelper {

    @Value("${jwt.auth.app}")
    private String appName;

    @Value("${jwt.auth.secret_key}")
    private String secretKey;

    @Value("${jwt.auth.expires_in}")
    private int expiresIn;

    // GENERATE JWT WITH TOKEN VERSION
    public String generateToken(User user) {

        return Jwts.builder()
                .issuer(appName)
                .subject(user.getEmail())
                .claim("tokenVersion", user.getTokenVersion())
                .issuedAt(new Date())
                .expiration(generateExpirationDate())
                .signWith(getSigningKey())
                .compact();
    }

    private SecretKey getSigningKey() {

        byte[] keyBytes = Decoders.BASE64.decode(secretKey);

        return Keys.hmacShaKeyFor(keyBytes);
    }

    private Date generateExpirationDate() {

        return new Date(
                System.currentTimeMillis()
                        + expiresIn * 1000L
        );
    }

    public String getToken(HttpServletRequest request) {

        String authHeader =
                request.getHeader("Authorization");

        if (authHeader != null &&
                authHeader.startsWith("Bearer ")) {

            return authHeader.substring(7);
        }

        return null;
    }

    public String getUserNameFromToken(String token) {

        try {
            return getAllClaimsFromToken(token).getSubject();

        } catch (JwtException | IllegalArgumentException e) {
            return null;
        }
    }

    // VALIDATE JWT AND TOKEN VERSION
    public Boolean validateToken(
            String token,
            UserDetails userDetails) {

        try {

            if (!(userDetails instanceof User user)) {
                return false;
            }

            Claims claims = getAllClaimsFromToken(token);

            String username = claims.getSubject();

            Date expiration = claims.getExpiration();

            Long tokenVersion =
                    claims.get("tokenVersion", Long.class);

            return username != null
                    && username.equals(user.getUsername())
                    && expiration != null
                    && expiration.after(new Date())
                    && tokenVersion != null
                    && tokenVersion == user.getTokenVersion()
                    && user.isEnabled()
                    && user.isAccountNonLocked()
                    && user.isAccountNonExpired()
                    && user.isCredentialsNonExpired();

        } catch (JwtException | IllegalArgumentException e) {

            return false;
        }
    }

    private Claims getAllClaimsFromToken(String token) {

        return Jwts.parser()
                .verifyWith(getSigningKey())
                .requireIssuer(appName)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}