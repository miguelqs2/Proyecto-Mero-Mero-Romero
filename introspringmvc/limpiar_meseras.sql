-- Elimina TODAS las cuentas de meseras de prueba (Maria, Ana, Sofia, Carlos, Jenny Son, Nicole).
-- Los pedidos y ventas NO se borran: cada pedido guarda el nombre de la mesera como texto.
-- Ejecutar en MySQL (phpMyAdmin, MySQL Workbench o consola) con la aplicación detenida.
USE mero_mero_romero;
DELETE FROM meseras;
ALTER TABLE meseras AUTO_INCREMENT = 1;
