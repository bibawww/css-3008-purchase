package com.css.purchase.handler;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class MeController {

  @GetMapping("/api/me")
  @Operation(summary = "Who am I: the name and authorities from the token")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "OK",
          content = @Content(schema = @Schema(implementation = MeResponse.class))),
      @ApiResponse(responseCode = "401", description = "UNAUTHENTICATED",
          content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  })
  public MeResponse me(Authentication authentication) {
    List<String> authorities = authentication.getAuthorities().stream()
        .map(GrantedAuthority::getAuthority)
        .sorted()
        .toList();
    return new MeResponse(authentication.getName(), authorities);
  }
}
