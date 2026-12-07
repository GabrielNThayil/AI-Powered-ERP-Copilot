package com.example.erp.service;

import com.example.erp.util.PageUtils;
import com.example.erp.util.EnumParser;
import com.example.erp.dto.leave.LeaveRequestApprovalDTO;
import com.example.erp.dto.leave.LeaveRequestCreateDTO;
import com.example.erp.dto.leave.LeaveRequestDTO;
import com.example.erp.dto.employee.EmployeeDTO;
import com.example.erp.entity.LeaveRequest;
import com.example.erp.entity.Employee;
import com.example.erp.entity.User;
import com.example.erp.exception.AppException;
import com.example.erp.exception.ResourceNotFoundException;
import com.example.erp.repository.LeaveRequestRepository;
import com.example.erp.repository.EmployeeRepository;
import com.example.erp.mapper.LeaveRequestMapper;
import com.example.erp.service.AuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Service for LeaveRequest management
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class LeaveRequestService {

    private final LeaveRequestRepository leaveRequestRepository;
    private final EmployeeRepository employeeRepository;
    private final LeaveRequestMapper leaveRequestMapper;
    private final AuditLogService auditLogService;

    /**
     * Create a new leave request
     */
    public LeaveRequestDTO createLeaveRequest(LeaveRequestCreateDTO dto, User currentUser) {
        // Check if the employee exists
        Employee employee = employeeRepository.findById(dto.getEmployeeId())
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found with ID: " + dto.getEmployeeId()));

        // Employees submit their own leave requests: the employee in the request must be the caller.

        Employee currentEmployee = employeeRepository.findByUserId(currentUser.getId())
                .orElseThrow(() -> new AppException("Current user is not associated with an employee record"));

        if (!dto.getEmployeeId().equals(currentEmployee.getId())) {
            throw new AppException("Employees can only create leave requests for themselves");
        }

        // Validate dates
        if (dto.getEndDate().isBefore(dto.getStartDate())) {
            throw new AppException("End date must be after start date");
        }

        // Create leave request entity
        LeaveRequest leaveRequest = leaveRequestMapper.toEntity(dto);
        leaveRequest.setEmployee(employee);
        leaveRequest.setStatus(LeaveRequest.LeaveStatus.PENDING);

        // Save leave request
        LeaveRequest savedLeaveRequest = leaveRequestRepository.save(leaveRequest);

        // Log the creation
        auditLogService.log(currentUser, "CREATE_LEAVE_REQUEST", "LEAVE_REQUEST", savedLeaveRequest.getId(),
                "Created leave request for employee: " + employee.getEmployeeId());

        // Convert to DTO
        return leaveRequestMapper.toDto(savedLeaveRequest);
    }

    /**
     * Get leave request by ID
     */
    public LeaveRequestDTO getLeaveRequestById(UUID id) {
        LeaveRequest leaveRequest = leaveRequestRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Leave request not found with ID: " + id));
        return leaveRequestMapper.toDto(leaveRequest);
    }

    /**
     * Get leave requests by employee ID
     */
    public java.util.List<LeaveRequestDTO> getLeaveRequestsByEmployeeId(UUID employeeId) {
        java.util.List<LeaveRequest> leaveRequests = leaveRequestRepository.findByEmployeeId(employeeId);
        return leaveRequests.stream()
                .map(leaveRequestMapper::toDto)
                .collect(Collectors.toList());
    }

    /**
     * Get leave requests by status
     */
    public java.util.List<LeaveRequestDTO> getLeaveRequestsByStatus(String status) {
        java.util.List<LeaveRequest> leaveRequests = leaveRequestRepository.findByStatus(EnumParser.parse(LeaveRequest.LeaveStatus.class, status, "leave status"));
        return leaveRequests.stream()
                .map(leaveRequestMapper::toDto)
                .collect(Collectors.toList());
    }

    /**
     * Get leave requests by date range
     */
    public java.util.List<LeaveRequestDTO> getLeaveRequestsByDateRange(LocalDateTime startDate, LocalDateTime endDate) {
        java.util.List<LeaveRequest> leaveRequests = leaveRequestRepository.findByStartDateBetween(startDate, endDate);
        return leaveRequests.stream()
                .map(leaveRequestMapper::toDto)
                .collect(Collectors.toList());
    }

    /**
     * Get all leave requests with pagination, sorting, and filtering
     * Managers can see leave requests for their department, admins can see all, employees can see their own.
     * We'll implement filtering in the service based on the current user's role.
     */
    public Page<LeaveRequestDTO> getAllLeaveRequests(int page, int size, String sortBy, String direction,
                                                     UUID employeeId, String status,
                                                     LocalDateTime startDate, LocalDateTime endDate,
                                                     User currentUser) {
        Sort sort = direction.equalsIgnoreCase(Sort.Direction.ASC.name()) ?
                Sort.by(sortBy).ascending() :
                Sort.by(sortBy).descending();

        Pageable pageable = PageRequest.of(page, size, sort);

        // Load everything in the requested order; filters below run in memory, then one page is cut out.
        java.util.List<LeaveRequest> allLeaveRequests = leaveRequestRepository.findAll(pageable.getSort());

        // Apply filters
        java.util.List<LeaveRequest> filteredList = allLeaveRequests.stream()
                .filter(lr -> employeeId == null ||
                        lr.getEmployee().getId().equals(employeeId))
                .filter(lr -> status == null ||
                        lr.getStatus() != null && lr.getStatus().name().equalsIgnoreCase(status))
                .filter(lr -> startDate == null ||
                        !lr.getStartDate().isBefore(startDate))
                .filter(lr -> endDate == null ||
                        !lr.getEndDate().isAfter(endDate))
                .collect(Collectors.toList());

        // Apply role-based filtering
        java.util.List<LeaveRequest> roleFilteredList = filteredList.stream()
                .filter(lr -> {
                    // If current user is an employee, they can only see their own leave requests
                    if (currentUser.getRole() == User.Role.EMPLOYEE) {
                        Employee currentEmployee = employeeRepository.findByUserId(currentUser.getId())
                                .orElseThrow(() -> new AppException("Current user is not associated with an employee record"));
                        return lr.getEmployee().getId().equals(currentEmployee.getId());
                    }
                    // If current user is a manager, they can see leave requests for their department
                    // Managers and admins currently see all requests (not only their own department's).
                    // If current user is an admin, they can see all.
                    return true;
                })
                .collect(Collectors.toList());

        // Create a new page with filtered content
        java.util.List<LeaveRequest> filteredPageContent = PageUtils.pageContent(roleFilteredList, pageable);

        return new PageImpl<>(filteredPageContent, pageable, roleFilteredList.size())
                .map(leaveRequestMapper::toDto);
    }

    /**
     * Approve or reject a leave request
     * Only managers can approve/reject leave requests for their department employees.
     */
    public LeaveRequestDTO approveOrRejectLeaveRequest(UUID id, LeaveRequestApprovalDTO dto, User currentUser) {
        LeaveRequest leaveRequest = leaveRequestRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Leave request not found with ID: " + id));

        // Check if the leave request is pending
        if (leaveRequest.getStatus() != LeaveRequest.LeaveStatus.PENDING) {
            throw new AppException("Leave request is not in pending status");
        }

        // Check if the current user is a manager of the employee's department
        Employee employee = leaveRequest.getEmployee();
        Employee currentEmployee = employeeRepository.findByUserId(currentUser.getId())
                .orElseThrow(() -> new AppException("Current user is not associated with an employee record"));

        // Any manager or admin may decide a request; restricting managers to their own department is a planned improvement.
        if (currentUser.getRole() != User.Role.MANAGER &&
                currentUser.getRole() != User.Role.ADMIN) {
            throw new AppException("Only managers and admins can approve or reject leave requests");
        }


        // Update the leave request
        if (dto.getStatus() != null) {
            LeaveRequest.LeaveStatus decision = EnumParser.parse(LeaveRequest.LeaveStatus.class, dto.getStatus(), "leave status");
            if (decision != LeaveRequest.LeaveStatus.APPROVED && decision != LeaveRequest.LeaveStatus.REJECTED) {
                throw new AppException("A decision must be APPROVED or REJECTED");
            }
            leaveRequest.setStatus(decision);
        }
        if (dto.getApprovedAt() != null) {
            leaveRequest.setApprovedAt(dto.getApprovedAt());
        } else {
            leaveRequest.setApprovedAt(LocalDateTime.now());
        }
        leaveRequest.setApprovedBy(currentEmployee);

        // Save the updated leave request
        LeaveRequest updatedLeaveRequest = leaveRequestRepository.save(leaveRequest);

        // Log the action
        auditLogService.log(currentUser,
                "APPROVED".equalsIgnoreCase(dto.getStatus()) ? "APPROVE_LEAVE_REQUEST" : "REJECT_LEAVE_REQUEST",
                "LEAVE_REQUEST", updatedLeaveRequest.getId(),
                "Leave request " + dto.getStatus().toLowerCase() + " for employee: " + employee.getEmployeeId());

        // Convert to DTO
        return leaveRequestMapper.toDto(updatedLeaveRequest);
    }

    /**
     * Cancel a leave request
     * Only the employee who created it can cancel, and only if it's pending.
     */
    public LeaveRequestDTO cancelLeaveRequest(UUID id, User currentUser) {
        LeaveRequest leaveRequest = leaveRequestRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Leave request not found with ID: " + id));

        // Check if the leave request is pending
        if (leaveRequest.getStatus() != LeaveRequest.LeaveStatus.PENDING) {
            throw new AppException("Only pending leave requests can be cancelled");
        }

        // Check if the current user is the employee who created the request
        Employee currentEmployee = employeeRepository.findByUserId(currentUser.getId())
                .orElseThrow(() -> new AppException("Current user is not associated with an employee record"));

        if (!leaveRequest.getEmployee().getId().equals(currentEmployee.getId())) {
            throw new AppException("Only the employee who created the leave request can cancel it");
        }

        // Cancelled requests are kept (not deleted) so they stay in the history and audit log.
        leaveRequest.setStatus(LeaveRequest.LeaveStatus.CANCELLED);

        // Save the updated leave request
        LeaveRequest updatedLeaveRequest = leaveRequestRepository.save(leaveRequest);

        // Log the cancellation
        auditLogService.log(currentUser, "CANCEL_LEAVE_REQUEST", "LEAVE_REQUEST", updatedLeaveRequest.getId(),
                "Cancelled leave request for employee: " + leaveRequest.getEmployee().getEmployeeId());

        // Convert to DTO
        return leaveRequestMapper.toDto(updatedLeaveRequest);
    }
}