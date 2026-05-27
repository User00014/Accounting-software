package com.accounting.app.config;

import com.accounting.app.domain.User;
import com.accounting.app.dto.RegisterRequest;
import com.accounting.app.repository.UserRepository;
import com.accounting.app.service.AuthService;
import com.accounting.app.service.ImportExportService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

@Component
@ConditionalOnProperty(name = "app.import-legacy-csv", havingValue = "true")
public class LegacyCsvImportRunner implements CommandLineRunner {

    private final ImportExportService importExportService;
    private final UserRepository userRepository;
    private final AuthService authService;
    private final ApplicationContext applicationContext;

    @Value("${app.import-legacy-csv.dir:../账本}")
    private String csvDirectory;

    @Value("${app.import-legacy-csv.account-name:}")
    private String accountName;

    public LegacyCsvImportRunner(ImportExportService importExportService,
                                 UserRepository userRepository,
                                 AuthService authService,
                                 ApplicationContext applicationContext) {
        this.importExportService = importExportService;
        this.userRepository = userRepository;
        this.authService = authService;
        this.applicationContext = applicationContext;
    }

    @Override
    public void run(String... args) throws Exception {
        User user = resolveTargetUser();
        Path directory = Path.of(csvDirectory).toAbsolutePath().normalize();
        MultipartFile[] files = new MultipartFile[]{
                localFile(directory.resolve("2009家庭账簿-收支分类表.csv")),
                localFile(directory.resolve("2009家庭账簿-账户列表.csv")),
                localFile(directory.resolve("2009家庭账簿-记账记录.csv"))
        };

        Map<String, Object> result = importExportService.importFiles(user.getId(), files, null);
        System.out.println("LEGACY_IMPORT_OK user=" + user.getUsername() + " result=" + result);
        System.exit(org.springframework.boot.SpringApplication.exit(applicationContext, () -> 0));
    }

    private User resolveTargetUser() {
        if (accountName != null && !accountName.isBlank()) {
            return userRepository.findByUsername(accountName.trim())
                    .orElseGet(() -> register(accountName.trim()));
        }

        List<User> users = userRepository.findAllByOrderByUsernameAsc();
        if (!users.isEmpty()) {
            return users.get(0);
        }
        return register("家庭账本");
    }

    private User register(String username) {
        @SuppressWarnings("unchecked")
        Map<String, Object> userPayload = (Map<String, Object>) authService.register(new RegisterRequest(username)).get("user");
        Long userId = ((Number) userPayload.get("id")).longValue();
        return authService.getUserById(userId);
    }

    private MultipartFile localFile(Path path) throws IOException {
        return new LocalCsvFile(path.getFileName().toString(), Files.readAllBytes(path));
    }

    private record LocalCsvFile(String originalFilename, byte[] bytes) implements MultipartFile {
        @Override
        public String getName() {
            return "files";
        }

        @Override
        public String getOriginalFilename() {
            return originalFilename;
        }

        @Override
        public String getContentType() {
            return "text/csv";
        }

        @Override
        public boolean isEmpty() {
            return bytes.length == 0;
        }

        @Override
        public long getSize() {
            return bytes.length;
        }

        @Override
        public byte[] getBytes() {
            return bytes;
        }

        @Override
        public InputStream getInputStream() {
            return new ByteArrayInputStream(bytes);
        }

        @Override
        public void transferTo(java.io.File dest) throws IOException {
            Files.write(dest.toPath(), bytes);
        }
    }
}
