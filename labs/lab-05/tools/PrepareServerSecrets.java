import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.SecureRandom;
import java.util.Base64;

/** Run locally with Java 21 and the application's dependency classpath. Never commit its output. */
class PrepareServerSecrets {
    private static final SecureRandom RANDOM = new SecureRandom();

    private static String secret(int bytes) {
        byte[] data = new byte[bytes];
        RANDOM.nextBytes(data);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(data);
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 1) throw new IllegalArgumentException("Provide the ignored local output file path");
        Path output = Path.of(args[0]);
        var encoder = new BCryptPasswordEncoder(12);
        var result = new StringBuilder("# LOCAL ONLY: passwords and server secrets. Do not commit or share publicly.\n");
        result.append("CSS_JWT_SECRET=").append(secret(48)).append('\n');
        for (String role : new String[]{"CLIENT", "STAFF", "ADMIN"}) {
            String password = secret(24);
            String key = "QORGAU_" + role;
            result.append(key).append("_USERNAME=defense-").append(role.toLowerCase()).append('\n');
            result.append(key).append("_PASSWORD=").append(password).append('\n');
            result.append(key).append("_PASSWORD_HASH={bcrypt}").append(encoder.encode(password)).append('\n');
        }
        Files.writeString(output, result.toString(), StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
        System.out.println("Server credentials saved locally to " + output.toAbsolutePath());
        System.out.println("Only USERNAME, PASSWORD_HASH and CSS_JWT_SECRET belong in the server environment.");
    }
}
