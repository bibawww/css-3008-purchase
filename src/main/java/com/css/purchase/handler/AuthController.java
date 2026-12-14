package com.css.purchase.handler;

import com.css.purchase.config.TokenService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The only call that sees a password. */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

  private final AuthenticationManager authenticationManager;
  private final TokenService tokens;

  public AuthController(AuthenticationManager authenticationManager, TokenService tokens) {
    this.authenticationManager = authenticationManager;
    this.tokens = tokens;
  }

  @PostMapping("/login")
  @Operation(summary = "Log in and get a 15-minute access token")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Token issued",
          content = @Content(schema = @Schema(implementation = TokenResponse.class))),
      @ApiResponse(responseCode = "400", description = "VALIDATION",
          content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
      @ApiResponse(responseCode = "401", description = "UNAUTHENTICATED: bad username or password",
          content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  })
  public TokenResponse login(@Valid @RequestBody LoginRequest body) {
    Authentication authentication;
    try {
      authentication = authenticationManager.authenticate(
          UsernamePasswordAuthenticationToken.unauthenticated(body.username(), body.password()));
    } catch (AuthenticationException ex) {
      // unknown user and wrong password look the same from outside
      throw new BadCredentialsException("bad username or password");
    }
    List<String> roles = authentication.getAuthorities().stream()
        .map(GrantedAuthority::getAuthority)
        .map(a -> a.startsWith("ROLE_") ? a.substring("ROLE_".length()) : a)
        .sorted()
        .toList();
    String token = tokens.issue(authentication.getName(), roles);
    return new TokenResponse(token, "Bearer", tokens.expiresInSeconds());
  }
}
