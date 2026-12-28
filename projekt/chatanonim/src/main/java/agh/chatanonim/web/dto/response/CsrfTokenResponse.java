package agh.chatanonim.web.dto.response;

public record CsrfTokenResponse(

        String headerName,
        String token

) {
    // Ochrona tokenu przed przypadkowym logowaniem
    @Override
    public String toString() {
        return "CsrfTokenResponse{token=[PROTECTED]}";
    }
}