package vn.techstore.data;

import vn.techstore.model.Models.*;

/** All writes either complete entirely or leave the previous state intact. */
public interface Store extends AutoCloseable {
    Snapshot load();
    void saveCategory(Category category);
    void deleteCategory(int id);
    void saveProduct(Product product, Product expected);
    void deleteProduct(String sku);
    void saveCustomer(Customer customer);
    void deleteCustomer(int id);
    int checkout(Sale sale);
    String description();

    @Override default void close() {
    }
}
