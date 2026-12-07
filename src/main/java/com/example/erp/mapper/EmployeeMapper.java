package com.example.erp.mapper;

import com.example.erp.dto.employee.EmployeeDTO;
import com.example.erp.dto.employee.EmployeeCreateDTO;
import com.example.erp.dto.employee.EmployeeUpdateDTO;
import com.example.erp.entity.Employee;
import com.example.erp.entity.Department;
import org.mapstruct.*;

import java.util.UUID;

/**
 * Mapper for Employee entity and DTOs
 */
@Mapper(componentModel = "spring")
public interface EmployeeMapper {

    @Mapping(target = "userId", source = "user.id")
    @Mapping(target = "departmentId", source = "department.id")
    @Mapping(target = "departmentName", source = "department.name")
    EmployeeDTO toDto(Employee employee);

    // Department and user are resolved and set by the service layer.
    Employee toEntity(EmployeeCreateDTO dto);

    void updateEntityFromDto(EmployeeUpdateDTO dto, @MappingTarget Employee employee);
}