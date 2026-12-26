package com.infraresolve.controller;

import com.infraresolve.dto.ComplaintDiscoveryResponse;
import com.infraresolve.dto.ComplaintHistoryResponse;
import com.infraresolve.dto.ComplaintResponse;
import com.infraresolve.dto.ConfirmComplaintRequest;
import com.infraresolve.dto.CreateComplaintRequest;
import com.infraresolve.dto.ReopenComplaintRequest;
import com.infraresolve.dto.UpdateComplaintRequest;
import com.infraresolve.enums.ComplaintStatus;
import com.infraresolve.exception.BadRequestException;
import com.infraresolve.service.ComplaintDiscoveryService;
import com.infraresolve.service.ComplaintService;
import com.infraresolve.service.FileStorageService.StoredPhoto;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/complaints")
public class ComplaintController {

    private final ComplaintService complaintService;
    private final ComplaintDiscoveryService complaintDiscoveryService;

    public ComplaintController(
            ComplaintService complaintService,
            ComplaintDiscoveryService complaintDiscoveryService) {
        this.complaintService = complaintService;
        this.complaintDiscoveryService = complaintDiscoveryService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ComplaintResponse> createComplaint(
            @Valid @ModelAttribute CreateComplaintRequest request,
            @RequestParam("photo") List<MultipartFile> photos,
            Authentication authentication) {
        if (photos == null || photos.size() != 1) {
            throw new BadRequestException("Exactly one photo is required");
        }
        ComplaintResponse created = complaintService.createComplaint(request, photos.get(0), authentication.getName());
        return ResponseEntity
                .created(URI.create("/api/complaints/" + created.getId()))
                .body(created);
    }

    @GetMapping("/my")
    public ResponseEntity<List<ComplaintResponse>> getMyComplaints(
            @RequestParam(required = false) ComplaintStatus status,
            Authentication authentication) {
        return ResponseEntity.ok(complaintService.getMyComplaints(authentication.getName(), status));
    }

    @GetMapping("/discover")
    public ResponseEntity<List<ComplaintDiscoveryResponse>> discoverComplaints(
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) String keyword,
            Authentication authentication) {
        return ResponseEntity.ok(
                complaintDiscoveryService.discoverActiveComplaints(
                        authentication.getName(), categoryId, location, keyword)
        );
    }

    @GetMapping("/voted")
    public ResponseEntity<List<ComplaintDiscoveryResponse>> getMyVotedComplaints(Authentication authentication) {
        return ResponseEntity.ok(complaintDiscoveryService.getMyVotedComplaints(authentication.getName()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ComplaintResponse> getComplaintDetails(
            @PathVariable Long id,
            Authentication authentication) {
        return ResponseEntity.ok(complaintService.getComplaintDetails(id, authentication.getName()));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ComplaintResponse> updateComplaint(
            @PathVariable Long id,
            @Valid @RequestBody UpdateComplaintRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(complaintService.updateComplaint(id, request, authentication.getName()));
    }

    @PutMapping("/{id}/confirm")
    public ResponseEntity<ComplaintResponse> confirmComplaint(
            @PathVariable Long id,
            @Valid @RequestBody ConfirmComplaintRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(complaintService.confirmComplaint(id, request, authentication.getName()));
    }

    @PutMapping("/{id}/reopen")
    public ResponseEntity<ComplaintResponse> reopenComplaint(
            @PathVariable Long id,
            @Valid @RequestBody ReopenComplaintRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(complaintService.reopenComplaint(id, request, authentication.getName()));
    }

    @GetMapping("/{id}/photo")
    public ResponseEntity<Resource> getBeforePhoto(
            @PathVariable Long id,
            Authentication authentication) {
        return buildPhotoResponse(complaintService.getBeforePhoto(id, authentication.getName()));
    }

    @GetMapping("/{id}/after-photo")
    public ResponseEntity<Resource> getAfterPhoto(
            @PathVariable Long id,
            Authentication authentication) {
        return buildPhotoResponse(complaintService.getAfterPhoto(id, authentication.getName()));
    }

    private ResponseEntity<Resource> buildPhotoResponse(StoredPhoto storedPhoto) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(storedPhoto.mediaType());
        headers.setContentDisposition(
                ContentDisposition.inline().filename(storedPhoto.filename()).build()
        );
        headers.setCacheControl(CacheControl.noStore().cachePrivate());

        return ResponseEntity.ok()
                .headers(headers)
                .body(storedPhoto.resource());
    }

    @GetMapping("/{id}/history")
    public ResponseEntity<List<ComplaintHistoryResponse>> getComplaintHistory(
            @PathVariable Long id,
            Authentication authentication) {
        return ResponseEntity.ok(complaintService.getComplaintHistory(id, authentication.getName()));
    }

    @GetMapping("/{id}/history/{historyId}/photo")
    public ResponseEntity<Resource> getHistoryPhoto(
            @PathVariable Long id,
            @PathVariable Long historyId,
            Authentication authentication) {
        return buildPhotoResponse(complaintService.getHistoryPhoto(id, historyId, authentication.getName()));
    }
}
