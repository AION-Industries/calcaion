using System;
using System.Globalization;

namespace Calculator
{
    public class Calculator
    {
        private double number1 = 0;


        private string currentText = "";


        private string operation = "";


        private bool newNumber = true;

        private bool error = false;

        private string lastOperation = "";

        private double lastOperand = 0;



        public void EnterDigit(int digit)
        {
            if (error)
                Clear();

            if (newNumber)
            {
                currentText = digit.ToString(CultureInfo.InvariantCulture);
                newNumber = false;
            }
            else if (currentText == "0")
            {
                currentText = digit.ToString(CultureInfo.InvariantCulture);
            }
            else if (currentText == "-0")
            {
                currentText = "-" + digit.ToString(CultureInfo.InvariantCulture);
            }
            else
            {
                currentText += digit.ToString(CultureInfo.InvariantCulture);
            }
        }



        public void EnterDot()
        {
            if (error)
                Clear();

            if (newNumber)
            {
                currentText = "0.";
                newNumber = false;
                return;
            }

            if (!currentText.Contains("."))
            {
                currentText += ".";
            }
        }



        public void ChangeSign()
        {
            if (error || string.IsNullOrEmpty(currentText))
                return;

            if (currentText.StartsWith("-"))
                currentText = currentText.Substring(1);
            else
                currentText = "-" + currentText;
        }



        public void SetOperation(string op)
        {
            if (error)
                return;

            if (!string.IsNullOrEmpty(operation) && !newNumber)
            {
                // A fresh operand was typed: evaluate the pending operation
                // first so chained expressions (2+3+4=) work correctly.
                if (!TryApply(operation, number1, GetCurrentNumber(), out double interim))
                    return;

                number1 = interim;
                currentText = Format(interim);
            }
            else
            {
                number1 = GetCurrentNumber();
            }

            operation = op;
            newNumber = true;
        }


        // محاسبه نتیجه
        public void Calculate()
        {
            if (error)
                return;

            if (string.IsNullOrEmpty(operation))
            {
                // Repeated '=' re-applies the last operation (5+3== -> 8).
                if (!string.IsNullOrEmpty(lastOperation))
                {
                    if (!TryApply(lastOperation, GetCurrentNumber(), lastOperand, out double repeated))
                        return;

                    number1 = repeated;
                    currentText = Format(repeated);
                    newNumber = true;
                }
                return;
            }

            double number2 = GetCurrentNumber();

            if (!TryApply(operation, number1, number2, out double result))
                return;

            lastOperation = operation;
            lastOperand = number2;
            operation = "";
            number1 = result;
            currentText = Format(result);
            newNumber = true;
        }



        public void SquareRoot()
        {
            if (error)
                return;

            double num = GetCurrentNumber();

            if (num < 0)
            {
                SetError("Error");
                return;
            }

            ShowResult(Math.Sqrt(num));
        }
        public void Percent()
        {
            if (error)
                return;

            double num = GetCurrentNumber();
            double result;

            // Windows-calculator semantics: 200 + 10% -> 220,
            // but a plain 50% -> 0.5.
            if (operation == "+" || operation == "-")
                result = number1 * num / 100.0;
            else
                result = num / 100.0;

            ShowResult(result);
        }
        public void Reciprocal()
        {
            if (error)
                return;

            double num = GetCurrentNumber();
            if (num == 0)
            {
                SetError("Cannot divide by zero");
                return;
            }

            ShowResult(1.0 / num);
        }




        public void Clear()
        {
            number1 = 0;
            currentText = "";
            operation = "";
            lastOperation = "";
            lastOperand = 0;
            error = false;
            newNumber = true;
        }
        public void ClearEntry()
        {
            currentText = "0";
            newNumber = true;
            error = false;
        }
        public void Backspace()
        {
            if (error)
            {
                ClearEntry();
                return;
            }

            if (newNumber)
                return;

            if (currentText.Length > 1)
                currentText = currentText.Remove(currentText.Length - 1);
            else
                currentText = "0";

            if (currentText == "" || currentText == "-")
                currentText = "0";
        }


        private bool TryApply(string op, double a, double b, out double result)
        {
            result = 0;

            switch (op)
            {
                case "+":
                    result = a + b;
                    break;
                case "-":
                    result = a - b;
                    break;
                case "*":
                    result = a * b;
                    break;
                case "/":
                    if (b == 0)
                    {
                        SetError("Cannot divide by zero");
                        return false;
                    }
                    result = a / b;
                    break;
                case "^":
                    result = Math.Pow(a, b);
                    break;
                default:
                    result = b;
                    return true;
            }

            if (double.IsNaN(result) || double.IsInfinity(result))
            {
                SetError("Error");
                result = 0;
                return false;
            }

            return true;
        }

        private void SetError(string message)
        {
            currentText = message;
            error = true;
            operation = "";
            newNumber = true;
        }

        private void ShowResult(double result)
        {
            if (double.IsNaN(result) || double.IsInfinity(result))
            {
                SetError("Error");
                return;
            }

            currentText = Format(result);
            newNumber = true;
        }

        private static string Format(double value)
        {
            if (value == 0)
                return "0";

            double rounded = Math.Round(value, 10);
            if (rounded == 0)
                return "0";

            return rounded.ToString("0.###############", CultureInfo.InvariantCulture);
        }

        private double GetCurrentNumber()
        {
            if (error || string.IsNullOrEmpty(currentText))
                return 0;

            return double.TryParse(currentText, NumberStyles.Float, CultureInfo.InvariantCulture, out double value)
                ? value
                : 0;
        }



        public string GetDisplay()
        {
            if (string.IsNullOrEmpty(currentText))
                return "0";

            return currentText;
        }
    }

}
