const CustomAlert = ({ icon, title, message, onClose, isVisible }) => {
  if (!isVisible) return null;

  return (
    <div className="alert-overlay">
      <div className="alert-content">
        <div className="alert-icon">{icon}</div>
        <h3>{title}</h3>
        <p>{message}</p>
        <button onClick={onClose} className="alert-button">
          OK
        </button>
      </div>
    </div>
  );
};

export default CustomAlert;