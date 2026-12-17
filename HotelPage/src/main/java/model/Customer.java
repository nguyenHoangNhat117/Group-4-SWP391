package model;


public class Customer {
    private String accountVersion;

    public String getAccountVersion() {
        return accountVersion;
    }

    public void setAccountVersion(String accountVersion) {
        this.accountVersion = accountVersion;
    }

    private int customerID;      // Unique identifier for the customer
    private String firstName;   // Customer's first name
    private String lastName;    // Customer's last name
    private String email;       // Customer's email address
    private String phone;       // Customer's phone number
    private String city;

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }
    private String avatar;      // URL or path to customer's profile image
    private User user;          // Associated user account details

    /**
     * Gets the customer's avatar/image URL.
     *
     * @return String representing the avatar path/URL
     */
    public String getAvatar() {
        return avatar;
    }

    /**
     * Sets the customer's avatar/image URL.
     *
     * @param avatar The path/URL to set as the customer's avatar
     */
    public void setAvatar(String avatar) {
        this.avatar = avatar;
    }

    /**
     * Default constructor creates an empty Customer object.
     */
    public Customer() {
    }

    /**
     * Creates a Customer with basic information (without avatar).
     *
     * @param customerID Unique identifier for the customer
     * @param firstName Customer's first name
     * @param lastName Customer's last name
     * @param email Customer's email address
     * @param phone Customer's phone number
     * @param user Associated User account object
     */
    public Customer(int customerID, String firstName, String lastName, String email,
            String phone, User user) {
        this.customerID = customerID;
        this.firstName = firstName;
        this.lastName = lastName;
        this.email = email;
        this.phone = phone;
        this.user = user;
    }

    /**
     * Creates a Customer with complete information (including avatar).
     *
     * @param customerID Unique identifier for the customer
     * @param firstName Customer's first name
     * @param lastName Customer's last name
     * @param email Customer's email address
     * @param phone Customer's phone number
     * @param avatar Path/URL to customer's profile image
     * @param user Associated User account object
     */
    public Customer(int customerID, String firstName, String lastName, String email,
            String phone,
            String avatar, User user) {
        this.customerID = customerID;
        this.firstName = firstName;
        this.lastName = lastName;
        this.email = email;
        this.phone = phone;
        this.avatar = avatar;
        this.user = user;
    }

    /**
     * Gets the customer's unique ID.
     *
     * @return Customer ID number
     */
    public int getCustomerID() {
        return customerID;
    }

    /**
     * Gets the customer's first name.
     *
     * @return First name as String
     */
    public String getFirstName() {
        return firstName;
    }

    /**
     * Gets the customer's last name.
     *
     * @return Last name as String
     */
    public String getLastName() {
        return lastName;
    }

    /**
     * Gets the customer's email address.
     *
     * @return Email address as String
     */
    public String getEmail() {
        return email;
    }

    /**
     * Gets the customer's phone number.
     *
     * @return Phone number as String
     */
    public String getPhone() {
        return phone;
    }

    /**
     * Gets the associated User account.
     *
     * @return User object containing login credentials
     */
    public User getUser() {
        return user;
    }

    /**
     * Sets the customer's unique ID.
     *
     * @param customerID The ID number to set
     */
    public void setCustomerID(int customerID) {
        this.customerID = customerID;
    }

    /**
     * Sets the customer's first name.
     *
     * @param firstName The first name to set
     */
    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    /**
     * Sets the customer's last name.
     *
     * @param lastName The last name to set
     */
    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    /**
     * Sets the customer's email address.
     *
     * @param email The email address to set
     */
    public void setEmail(String email) {
        this.email = email;
    }

    /**
     * Sets the customer's phone number.
     *
     * @param phone The phone number to set
     */
    public void setPhone(String phone) {
        this.phone = phone;
    }

    /**
     * Sets the associated User account.
     *
     * @param user The User object to associate
     */
    public void setUser(User user) {
        this.user = user;
    }
}
