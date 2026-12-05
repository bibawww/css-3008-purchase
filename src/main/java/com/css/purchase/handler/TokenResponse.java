package com.css.purchase.handler;

public record TokenResponse(String accessToken, String tokenType, long expiresIn) {
}
