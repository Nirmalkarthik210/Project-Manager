INSERT INTO settings VALUES ('scale','2'),('theme','Light');
INSERT INTO expense_categories(name) VALUES
('Materials'),('Labor'),('Subcontractor'),('Equipment Rental'),('Machinery'),('Transportation'),
('Fuel'),('Electrical'),('Plumbing'),('Site Expenses'),('Office Expenses'),('Permits and Approvals'),('Miscellaneous');
INSERT INTO payment_methods(name) VALUES ('Cash'),('Bank Transfer'),('Cheque'),('Card'),('Other');
INSERT INTO income_types(name,contract) VALUES
('Advance Payment',1),('Progress Payment',1),('Stage Payment',1),('Final Payment',1),
('Retention Release',1),('Additional Work Payment',1),('Other Income',0);
INSERT INTO material_units(name) VALUES
('Bags'),('Kg'),('Tons'),('Pieces'),('Numbers'),('Litres'),('Meters'),('Square Feet'),
('Square Meters'),('Cubic Feet'),('Cubic Meters'),('Loads'),('Boxes'),('Bundles'),('Other');
