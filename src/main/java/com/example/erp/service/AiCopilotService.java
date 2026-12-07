package com.example.erp.service;

import com.example.erp.entity.Expense;
import com.example.erp.entity.LeaveRequest;
import com.example.erp.dto.aicopilot.AiCopilotRequestDTO;
import com.example.erp.dto.aicopilot.AiCopilotResponseDTO;
import com.example.erp.entity.*;
import com.example.erp.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Service for AI Copilot integration with Gemini API
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AiCopilotService {

    private final GeminiClient geminiClient;
    private final EmployeeRepository employeeRepository;
    private final DepartmentRepository departmentRepository;
    private final LeaveRequestRepository leaveRequestRepository;
    private final ExpenseRepository expenseRepository;



    /**
     * Process a question and return an AI-generated response
     */
    public AiCopilotResponseDTO processQuestion(AiCopilotRequestDTO request) {
        String question = request.getQuestion().toLowerCase().trim();
        log.info("Processing question: {}", question);

        // Analyze the question to determine what data is needed
        String answer;
        List<String> suggestions = new ArrayList<>();

        // Common questions are answered directly from the database by keyword matching;
        // anything else goes to Gemini with live ERP data as context.
        if (question.contains("department") && question.contains("spent") && question.contains("most")) {
            // Which department spent the most this month?
            answer = getDepartmentWithHighestExpenseThisMonth();
            suggestions.add("Show the expense breakdown by department");
            suggestions.add("What was the total expense this month?");
        } else if (question.contains("total") && question.contains("expense") && question.contains("this month")) {
            // What was the total expense this month?
            answer = getTotalExpenseThisMonth();
            suggestions.add("Which department spent the most this month?");
            suggestions.add("Show the expense breakdown by department");
        } else if (question.contains("pending") && question.contains("leave")) {
            // How many pending leave requests?
            long pendingLeaves = leaveRequestRepository.countByStatus(LeaveRequest.LeaveStatus.PENDING);
            answer = "There are " + pendingLeaves + " pending leave requests.";
            suggestions.add("Show the list of pending leave requests");
            suggestions.add("How many approved leave requests are there?");
        } else if (question.contains("approved") && question.contains("leave")) {
            // How many approved leave requests?
            long approvedLeaves = leaveRequestRepository.countByStatus(LeaveRequest.LeaveStatus.APPROVED);
            answer = "There are " + approvedLeaves + " approved leave requests.";
            suggestions.add("Show the list of approved leave requests");
            suggestions.add("How many pending leave requests are there?");
        } else if (question.contains("new employees") && question.contains("this month")) {
            // How many new employees this month?
            LocalDateTime startOfMonth = LocalDateTime.now().withDayOfMonth(1).withHour(0).withMinute(0).withSecond(0).withNano(0);
            long newEmployees = employeeRepository.countNewEmployeesSince(startOfMonth);
            answer = "There are " + newEmployees + " new employees this month.";
            suggestions.add("Show the list of new employees this month");
            suggestions.add("How many employees do we have in total?");
        } else if (question.contains("total employees")) {
            // How many employees do we have in total?
            long totalEmployees = employeeRepository.count();
            answer = "We have " + totalEmployees + " employees in total.";
            suggestions.add("How many new employees this month?");
            suggestions.add("Show the employee count per department");
        } else if (question.contains("employees per department")) {
            // Show employee count per department
            List<Object[]> results = employeeRepository.countEmployeesPerDepartment();
            StringBuilder sb = new StringBuilder();
            sb.append("Employee count per department:\n");
            for (Object[] row : results) {
                String deptName = (String) row[1];
                Long count = ((Number) row[2]).longValue();
                sb.append("- ").append(deptName).append(": ").append(count).append("\n");
            }
            answer = sb.toString();
            suggestions.add("Which department has the most employees?");
            suggestions.add("Show the employee list for a specific department");
        } else if (question.matches(".*\\b(hello|hi|hey)\\b.*")) {
            answer = "Hello! I'm your AI Copilot. I can help you with questions about employees, departments, leaves, and expenses. Try asking:\n" +
                    "- How many employees do we have?\n" +
                    "- Which department spent the most this month?\n" +
                    "- How many pending leave requests are there?";
            suggestions.add("How many employees do we have?");
            suggestions.add("Which department spent the most this month?");
            suggestions.add("How many pending leave requests are there?");
        } else {
            // Not a known question: ask Gemini, giving it a snapshot of live ERP figures as context.
            answer = geminiClient.isConfigured()
                    ? geminiClient.generate(buildGeminiPrompt(request.getQuestion())).orElse(FALLBACK_ANSWER)
                    : FALLBACK_ANSWER;
            suggestions.add("How many employees do we have?");
            suggestions.add("How many pending leave requests are there?");
            suggestions.add("What was the total expense this month?");
        }

        return AiCopilotResponseDTO.builder()
                .answer(answer)
                .suggestions(suggestions.toArray(new String[0]))
                .build();
    }

    /**
     * Get the department with the highest expense this month
     */
    private String getDepartmentWithHighestExpenseThisMonth() {
        LocalDateTime startOfMonth = LocalDateTime.now().withDayOfMonth(1).withHour(0).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime endOfMonth = startOfMonth.plusMonths(1).minusSeconds(1);

        List<Object[]> results = expenseRepository.getDepartmentExpenseBreakdown(startOfMonth, endOfMonth);
        if (results.isEmpty()) {
            return "No expenses recorded this month.";
        }

        // Find the department with the highest total expense
        Optional<Object[]> max = results.stream()
                .max(Comparator.comparingDouble(o -> ((Number) o[2]).doubleValue()));

        if (max.isPresent()) {
            Object[] row = max.get();
            String departmentName = (String) row[1];
            Double totalExpense = ((Number) row[2]).doubleValue();
            return String.format("The %s department spent the most this month with a total of %.2f.", departmentName, totalExpense);
        } else {
            return "Unable to determine the department with the highest expense.";
        }
    }

    /**
     * Get the total expense this month
     */
    private String getTotalExpenseThisMonth() {
        LocalDateTime startOfMonth = LocalDateTime.now().withDayOfMonth(1).withHour(0).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime endOfMonth = startOfMonth.plusMonths(1).minusSeconds(1);

        Double total = expenseRepository.getTotalExpenseBetween(startOfMonth, endOfMonth);
        if (total == null) {
            total = 0.0;
        }
        return "The total expense this month is " + String.format("%.2f", total) + ".";
    }

    static final String FALLBACK_ANSWER = "I'm sorry, I don't have enough information to answer that question. "
            + "Please try rephrasing or ask about employees, departments, leaves, or expenses.";

    /**
     * Builds a prompt containing current ERP figures, so Gemini answers from this company's data
     * instead of general knowledge.
     */
    String buildGeminiPrompt(String question) {
        LocalDateTime startOfMonth = LocalDateTime.now().withDayOfMonth(1).withHour(0).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime endOfMonth = startOfMonth.plusMonths(1).minusSeconds(1);
        Double expenseThisMonth = expenseRepository.getTotalExpenseBetween(startOfMonth, endOfMonth);

        StringBuilder context = new StringBuilder();
        context.append("Total employees: ").append(employeeRepository.count()).append('\n');
        context.append("Departments: ").append(departmentRepository.count()).append('\n');
        context.append("Pending leave requests: ")
                .append(leaveRequestRepository.countByStatus(LeaveRequest.LeaveStatus.PENDING)).append('\n');
        context.append("Approved leave requests: ")
                .append(leaveRequestRepository.countByStatus(LeaveRequest.LeaveStatus.APPROVED)).append('\n');
        context.append("Pending expenses: ")
                .append(expenseRepository.countByStatus(Expense.ExpenseStatus.PENDING)).append('\n');
        context.append(String.format("Total expenses this month: %.2f%n", expenseThisMonth == null ? 0.0 : expenseThisMonth));
        context.append("Employees per department:\n");
        for (Object[] row : employeeRepository.countEmployeesPerDepartment()) {
            context.append("- ").append(row[1]).append(": ").append(row[2]).append('\n');
        }

        return "You are the assistant inside a company's ERP system. Answer the user's question using only "
                + "the data below. If the data is not enough to answer, say so briefly.\n\n"
                + "Company data:\n" + context + "\nQuestion: " + question;
    }
}
