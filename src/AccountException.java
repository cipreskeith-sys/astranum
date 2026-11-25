
/** Thrown for any user-facing account problem (bad password, name taken, ...). */
public class AccountException extends Exception {
    public AccountException(String message) { super(message); }
}
