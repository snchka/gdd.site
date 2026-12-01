package gdd.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import gdd.dto.ApprovalDto;
import gdd.dto.CreateDocumentRequest;
import gdd.dto.CreateVersionRequest;
import gdd.dto.DocumentDto;
import gdd.dto.RejectVersionRequest;
import gdd.dto.VersionDto;
import gdd.service.DocumentService;
import gdd.service.UserService;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@Validated
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('DESIGNER', 'REVIEWER', 'ADMIN')")
public class DocumentController {

    private final DocumentService documents;
    private final UserService users;

    @GetMapping("/projects/default")
    @PreAuthorize("hasAnyRole('DESIGNER', 'ADMIN')")
    public Map<String, Long> getDefaultProject() {
        return Map.of("projectId", documents.getDefaultProjectId());
    }

    @PostMapping("/documents")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('DESIGNER', 'ADMIN')")
    public DocumentDto createDocument(@Valid @RequestBody CreateDocumentRequest request) {
        return documents.createDocument(request, users.getCurrentUser());
    }

    @GetMapping("/documents")
    public List<DocumentDto> getDocuments(@RequestParam(name = "projectId", required = false) @Positive Long projectId) {
        return documents.getDocuments(projectId);
    }

    @GetMapping("/documents/{id}")
    public DocumentDto getDocument(@PathVariable("id") @Positive Long id) {
        return documents.getDocument(id);
    }

    @GetMapping("/documents/{id}/versions")
    public List<VersionDto> getVersions(@PathVariable("id") @Positive Long id) {
        return documents.getVersionsByDocument(id);
    }

    @PostMapping("/documents/{id}/versions")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('DESIGNER', 'ADMIN')")
    public VersionDto createVersion(@PathVariable("id") @Positive Long id,
                                    @Valid @RequestBody CreateVersionRequest request) {
        return documents.createNewVersion(id, request.content(), users.getCurrentUser());
    }

    @PostMapping("/versions/{id}/submit")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('DESIGNER', 'ADMIN')")
    public ApprovalDto submit(@PathVariable("id") @Positive Long id) {
        return documents.sendToReview(id);
    }

    @PostMapping("/versions/{id}/approve")
    @PreAuthorize("hasAnyRole('REVIEWER', 'ADMIN')")
    public ApprovalDto approve(@PathVariable("id") @Positive Long id) {
        return documents.approve(id, users.getCurrentUser());
    }

    @PostMapping("/versions/{id}/reject")
    @PreAuthorize("hasAnyRole('REVIEWER', 'ADMIN')")
    public ApprovalDto reject(@PathVariable("id") @Positive Long id,
                              @Valid @RequestBody RejectVersionRequest request) {
        return documents.reject(id, users.getCurrentUser(), request.comment());
    }
}
