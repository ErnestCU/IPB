-- schema.sql
-- Ejecuta este script en phpMyAdmin dentro de tu cuenta de Awardspace para crear la base de datos adecuada.

-- 1. Tabla de Productos
CREATE TABLE IF NOT EXISTS `products` (
  `id` INT AUTO_INCREMENT PRIMARY KEY,
  `name` VARCHAR(255) NOT NULL,
  `price` DOUBLE NOT NULL,
  `stock` INT NOT NULL DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 2. Tabla de Ventas
CREATE TABLE IF NOT EXISTS `sales` (
  `id` INT AUTO_INCREMENT PRIMARY KEY,
  `productId` INT NOT NULL,
  `productName` VARCHAR(255) NOT NULL,
  `priceAtSale` DOUBLE NOT NULL,
  `quantity` INT NOT NULL,
  `paymentMethod` VARCHAR(50) NOT NULL,
  `timestamp` BIGINT NOT NULL,
  `isPaid` TINYINT(1) NOT NULL DEFAULT 1,
  `debtorName` VARCHAR(255) NULL,
  `profitAtSale` DOUBLE NOT NULL DEFAULT 0.0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 3. Tabla de Compra de Dólares (Divisas)
CREATE TABLE IF NOT EXISTS `currency_purchases` (
  `id` INT AUTO_INCREMENT PRIMARY KEY,
  `usdAmount` DOUBLE NOT NULL,
  `rate` DOUBLE NOT NULL,
  `timestamp` BIGINT NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 4. Tabla de Historial de Inventario (Logs)
CREATE TABLE IF NOT EXISTS `inventory_logs` (
  `id` INT AUTO_INCREMENT PRIMARY KEY,
  `productId` INT NOT NULL,
  `productName` VARCHAR(255) NOT NULL,
  `changeAmount` INT NOT NULL,
  `type` VARCHAR(50) NOT NULL,
  `timestamp` BIGINT NOT NULL,
  `monthYear` VARCHAR(20) NOT NULL,
  `isManual` TINYINT(1) NOT NULL DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
