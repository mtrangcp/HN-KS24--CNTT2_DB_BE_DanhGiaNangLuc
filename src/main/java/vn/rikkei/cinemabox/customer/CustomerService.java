package vn.rikkei.cinemabox.customer;

import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.rikkei.cinemabox.common.ApiException;
import vn.rikkei.cinemabox.common.PageResponse;
import vn.rikkei.cinemabox.common.ResourceNotFoundException;

@Service
@Transactional(readOnly = true)
public class CustomerService {
    private final CustomerRepository customers;

    public CustomerService(CustomerRepository customers) {
        this.customers = customers;
    }

    @Transactional
    public CustomerResponse create(CreateCustomerRequest request) {
        Customer customer = new Customer();
        customer.setFullName(request.fullName());
        customer.setEmail(request.email());
        customer.setPhone(request.phone());
        customer.setMemberLevel(request.memberLevel());
        try {
            return CustomerResponse.from(customers.saveAndFlush(customer));
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(HttpStatus.CONFLICT, "CONFLICT", "Email đã tồn tại", ex);
        }
    }

    public CustomerResponse getById(Long id) {
        return customers.findById(id).map(CustomerResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khách hàng id=" + id));
    }

    public PageResponse<CustomerResponse> list(int page, int size) {
        if (page < 0 || size < 1 || size > 30) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "BAD_REQUEST", "page phải từ 0 và size phải từ 1 đến 30");
        }
        PageRequest request = PageRequest.of(page, size, Sort.by("email"));
        if (request.getOffset() > Integer.MAX_VALUE) {
            long total = customers.count();
            int totalPages = (int) Math.min(Integer.MAX_VALUE, (total + size - 1) / size);
            return new PageResponse<>(List.of(), page, size, total, totalPages);
        }
        return PageResponse.from(customers.findAll(request).map(CustomerResponse::from));
    }
}
