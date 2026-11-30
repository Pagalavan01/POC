banking-system/
│
├── backend/
│   └── src/main/java/com/banking/
│       │
│       ├── system1/                      # Transaction Gateway
│       │   ├── controller/
│       │   │   └── TransactionController.java
│       │   ├── service/
│       │   │   └── TransactionService.java
│       │   └── dto/
│       │       └── TransactionRequest.java
│       │
│       ├── system2/                      # Banking Core
│       │   ├── controller/
│       │   │   └── BankingController.java
│       │   ├── service/
│       │   │   ├── BankingService.java
│       │   │   └── PinHashService.java
│       │   └── dto/
│       │       └── BankingRequest.java
│       │
│       ├── model/                        # Database entities
│       │   ├── User.java
│       │   ├── Customer.java
│       │   ├── Card.java
│       │   └── Transaction.java
│       │
│       ├── repository/                   # Database operations
│       │   ├── UserRepository.java
│       │   ├── CustomerRepository.java
│       │   ├── CardRepository.java
│       │   └── TransactionRepository.java
│       │
│       ├── security/                     # Authentication & authorization
│       │   ├── SecurityConfig.java
│       │   └── JwtAuthenticationFilter.java
│       │
│       ├── config/
│       │   └── DataInitializer.java
│       │
│       └── BankingApplication.java
│
├── frontend/
│   └── src/
│       ├── components/
│       ├── pages/
│       ├── services/
│       └── App.jsx
│
└── README.md